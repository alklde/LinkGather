# 邻集 LinkGather · 社区团购 + 到店自提

> 以黑马点评（到店餐饮 UGC）为原型做的业务魔改：把「内容种草 + 优惠券」换成「团长开团 + 限时拼团 + 到店自提 + 团长分佣」，
> 技术侧保留了原项目最有价值的 Redis 实战链路，并补上缓存一致性、消息可靠性、库存对账这些面试常被追问的点。

## 1. 业务闭环

```
团长入驻 ──▶ 开店/上架商品 ──▶ 开团购活动（拼团价 / 成团人数 / 库存 / 截止时间）
                                   │
用户就近逛活动 ──▶ 下单（Redis 扣库存）──▶ 30 分钟待支付
                                   │
                        模拟支付（签名回调，幂等）──▶ 入团
                                   │
             满员成团 ─────────────┴────────────▶ 超时未成团：自动解散 + 退款 + 回滚库存
                │
        到店自提核销（6 位核销码）──▶ 已核销 ──▶ 用户评价（评分/图文/匿名，一单一评）
                                   │
                     按月生成团长结算账单（已核销金额 × 分佣比例）
```

与黑马点评的核心差异：

| 维度 | 黑马点评 | 邻集 LinkGather |
| --- | --- | --- |
| 核心对象 | 店铺 + 探店笔记 + 优惠券 | 团长 + 团购活动 + 拼团实例 + 订单 |
| 交易链路 | 秒杀优惠券（单机扣减） | 拼团下单 → 支付 → 成团/解散 → 核销 → 分佣结算 |
| 库存 | Redis 预扣 + 异步落库 | Redis Lua 原子扣减 + `t_stock_log` 流水 + 定时对账修复 |
| 异步链路 | 线程池 / 阻塞队列 | Redis Stream 消费组 + 手动 ACK + 重试 + 死信 |
| 订单状态 | 无 | 待支付 / 已支付 / 已核销 / 已取消 / 已退款 显式状态机 |
| 一致性 | 缓存旁路 | 多级缓存 + 逻辑过期 + 互斥重建 + 布隆防穿透 |
| 定时任务 | 无 | 延迟队列关单、拼团超时解散、凌晨库存对账 |
| 商家与内容 | 探店笔记、点赞、关注、签到 | 商品评价（评分/回复/审核/匿名）、分类、员工、营业状态、图片上传 |
| 经营能力 | 简单统计 | 成交趋势、热销商品、CSV/Excel 导出、WebSocket 来单提醒 |

## 2. 技术栈

| 分类 | 选型 | 版本 | 为什么用它 |
| --- | --- | --- | --- |
| 语言/运行时 | Java（编译 release 21） | — | 虚拟线程、`record`、switch 表达式、文本块 |
| 框架 | Spring Boot | 3.5.16 | 自动装配、虚拟线程开关、Actuator |
| 持久层 | MyBatis-Plus | 3.5.12 | 单表 CRUD 少写 SQL，复杂报表仍用 `@Select` 手写 |
| 数据库 | MySQL | 8.0 | 事务、唯一键做幂等、`FOR UPDATE` 收敛并发 |
| 缓存/协调 | Redis + Redisson | 7 / 3.52.0 | Lua 原子扣减、GEO 附近店铺、ZSet 热度、分布式锁、延迟队列 |
| 本地缓存 | Caffeine | Boot 托管 | 一级缓存挡热点，避免每次请求都走网络 |
| 认证 | JJWT | 0.12.6 | 无状态 access token + 可撤销 refresh token |
| 消息 | Redis Stream | 7 | 轻量、自带消费组与 pending 列表，不额外引中间件；生产可平滑换 RocketMQ |
| 文档 | springdoc-openapi | 2.8.9 | Swagger UI 直接演示接口 |
| 工程 | Maven 多模块 | 3.9.9 | 模块边界即领域边界，防止跨域直接改表 |
| 测试 | JUnit 5 + Mockito | Boot 托管 | 单测锁定签名、雪花、状态流转等纯逻辑 |

没有引入但简历/面试可以讲清「什么场景才上」的：RocketMQ（需要事务消息/亿级堆积时）、XXL-Job（多实例分布式调度）、Sentinel（限流熔断降级）、Prometheus + Grafana（可观测性）、ES（商品搜索 QPS/全文检索到量级再说）、分库分表（单表千万级再拆）。

## 3. 模块结构

```
linkgather
├── lg-common          通用能力：Result / 异常 / JWT / 用户上下文 / 雪花 / 分布式锁 /
│                      限流 / 多级缓存 / 布隆 / 事件总线 / 延迟队列 / 幂等
├── lg-user            登录注册、refresh 旋转、团长入驻审核
├── lg-shop            店铺（GEO 附近）、商品、SKU
├── lg-marketing       团购活动：开团、详情、热度榜、到点结束
├── lg-inventory       库存：Lua 扣减、流水、回滚、对账
├── lg-trade           订单/支付/拼团：下单、关单、回调、成团解散
├── lg-fulfillment     自提点、核销
├── lg-settlement      团长账单、库存对账报表
└── lg-app             启动类、MyBatis-Plus 插件、OpenAPI、application.yml
```

依赖方向严格单向：`common ← 领域模块 ← app`。领域之间只允许「上游依赖下游」，例如 `trade → marketing/inventory/user`，`settlement → trade`，禁止反向依赖，避免模块化单体退化成大泥球。

## 4. 核心设计

### 4.1 登录态

- access token（30 分钟）+ refresh token（7 天）双 token；refresh 一次即轮换，旧 `jti` 进 Redis 黑名单，防 token 重放。
- 拦截器解析 Bearer token，校验签名、类型、黑名单；`UserContext` 用 ThreadLocal 透传当前用户，`require()` 拿不到就抛 401。

### 4.2 读多写少：多级缓存

`Caffeine（本地 1 分钟）→ Redis（逻辑过期）→ MySQL`，四道防线：

1. **缓存穿透**：Guava 布隆过滤器（启动时预热店铺/商品 id），空值也缓存 60 秒。
2. **缓存击穿**：逻辑过期 + Redisson 互斥重建，抢不到锁的请求直接返回旧值（可用性优先）。
3. **缓存雪崩**：逻辑过期 + Redis TTL 比逻辑过期多 5 分钟，重建期间旧值始终可读；本地 Caffeine 兜住热点读。
4. **数据一致性**：写路径先更新 DB 再删缓存，活动详情只缓存不变部分，库存实时读 Redis。

### 4.3 库存：Lua + 流水 + 对账

- 扣减：`stock_deduct.lua`（存在性判断 + 余量判断 + `DECRBY` 原子完成），失败返回明确错误码，不会出现「查完再减」的竞态。
- 幂等：`t_stock_log` 的 `UNIQUE(order_no, type)` 保证同一订单只扣/只回滚一次。
- 回滚：先写 `ROLLBACK` 流水（唯一键冲突 = 已回滚），再补 Redis。
- 对账：`dbStock = totalStock + SUM(delta)`，与 Redis 不一致时以流水为准修正，并落 `t_reconcile_record`。
- 启动兜底：`StockBootstrap` 只为缺失的 key 用「总库存 + 流水」重建，绝不覆盖运行中的库存值（否则 Redis 重启会变相超卖）。

### 4.4 下单异步化：事件总线

```
submit ──(Lua 扣库存)──> publish order.create ──> Redis Stream
                                                      │ 消费组 order-create
                                                      ▼
                                     OrderCreateHandler ──> 落库 + 延迟队列注册
```

- 消费者手动 ACK：处理成功才 `XACK`；失败 `attempts+1` 重投；超过 3 次进 `order.create.dlq` 死信。
- 进程崩溃恢复：每轮先读 pending（`ReadOffset.from("0")`），再读新消息，保证「至少一次」。
- 与 Spring `@Transactional` 对齐：事务提交后再注册延迟任务（`AfterCommit`），避免回滚了却关了单。

### 4.5 关单与拼团解散

- 关单：Redisson `RDelayedQueue`，30 分钟到期后 `markClosed where status=0`（CAS），事务外回滚库存；另有定时扫描兜底。
- 成团：支付事务内 `FOR UPDATE` 锁拼团实例，`member_count+1`，满员则 `markSuccess` 并发布 `group.success` 事件。
- 解散：定时任务捞超时未成团的实例 → CAS 置解散 → 该团已支付订单批量退款 → 回滚库存 → 发 `group.dissolved`。
- 支付回调晚于关单：不复活订单，直接置退款，避免「已取消又成团」。

### 4.5.1 取消与退款（逆向链路）

- 取消：用户只能取消「待支付」订单，`markClosed where status=0` 条件更新成功才回滚库存（`AfterCommit`），重复取消返回 5002。
- 退款：只有「已支付且未核销」的订单能申请；一个订单最多一条退款单（`t_refund.order_no` 唯一键兜底并发）。
- 审核：管理员通过时先把退款单 CAS `0→1`，再锁订单、把订单 `1→4`、成员数 `-1`，事务提交后回滚库存；若订单已被拼团解散流程置为已退款，则直接返回，**不二次回滚**。
- 驳回：退款单 CAS `0→2`，订单保持已支付，不产生资金与库存变动。
- 状态机保护：已核销订单申请退款直接拒绝（5004），避免「核销后还能退款」的资损。

### 4.5.2 购物车与按活动拆单

- 为什么拆单：一个活动对应一个拼团实例，退款、超时解散都以「团」为单位。把多个团塞进一张订单，某个团解散时无法只退其中一部分，所以购物车结算时**按活动拆成多张订单**，共用 `batch_no`，再提供批次支付一次付完。
- 没有改成 `t_order_item` 头/明细结构：现有结算、解散、退款、对账都直接读 `t_order` 的活动与数量字段，改结构会牵动四条链路，收益与风险不匹配。
- 结算原子性：先整体校验「可参团 + 库存足够」，再逐活动扣库存、发 `order.create`；任一步失败就对已扣库存做 `ROLLBACK` 补偿，购物车条目保留以便重试。
- 批次支付：`POST /api/orders/batch/{batchNo}/pay` 只处理该批次中「已落库且待支付」的订单，所以重复调用天然幂等（没有待支付订单直接返回 5001）。

### 4.6 结算

`t_order(已核销) → t_group_activity → t_shop → t_leader` 三跳 JOIN 汇总，按团长 `commission_rate` 计算，`uk_leader_period` 保证同月重复生成幂等；账单状态 CAS 流转（待结算 → 已结算）。

### 4.7 可靠性小设计

| 问题 | 做法 |
| --- | --- |
| 重复下单/重复回调 | Redis `SETNX` 幂等键 + DB 唯一键双保险 |
| 支付回调重复 | `t_idempotent_record.biz_key = pay:{payNo}` 抢占，重复通知返回当前结果 |
| 回调验签 | HMAC-SHA256(`orderNo|amount|timestamp`)，时间窗 5 分钟防重放，金额二次校验 |
| 超卖 | Lua 原子扣减 + 流水唯一键 + 对账 |
| 时钟回拨 | 雪花算法检测回拨 > 5ms 直接拒绝生成 |
| 链路排查 | TraceIdFilter 注入 MDC + 响应头 `X-Trace-Id` |

### 4.8 评价与店铺运营（对齐外卖/到店的广度）

- **评价**：订单核销后才能评（`t_order.status=2`），`t_review.order_no` 唯一键保证一单一评；评分 1–5、文字 ≤500 字、最多 6 张图、可匿名。店铺详情返回平均分与评价数，团长可回复，平台管理员可隐藏/恢复。
- **店铺经营**：`t_category` 分类、`t_staff` 员工（店长/核销员）、`t_shop.business_status` 营业状态、商品编辑/上下架、本地图片上传（`/api/files`，生产可换 OSS）。
- **权限**：平台管理员可管理任意店铺，团长只能管理自己的店（`ShopAccessService`）；核销人放宽为「平台管理员 / 本店团长 / 本店核销员」。
- **统计与提醒**：近 7 天成交趋势、热销商品 TopN、订单 CSV/Excel 导出；支付成功后通过 WebSocket（`/ws/orders`，`?token=` 握手鉴权）向管理端广播来单提醒。

### 4.9 点评社区 / 营销 / 账号

- **社区**：`t_note` 笔记（标题、正文、最多 6 张图、可关联店铺/活动），关注流用一条 `user_id = 我 OR user_id IN (我关注的人)` 的倒序游标查询；热门榜用 Redis ZSet `lg:note:hot`（点赞 +1/-1），空榜时回退按点赞数排序。点赞/收藏/评论各一张表，计数用 `UPDATE ... SET count = count ± 1` 原子更新，不会因为并发丢计数。
- **营销**：店铺券/平台券（满减、折扣），`t_coupon` 是券模板，`t_user_coupon` 是用户持有实例。领取用 Lua 扣 Redis 库存 + DB `stock > 0` 条件更新，`uk_user_coupon` 保证一人一券（冲突时回补库存）；下单时把券 CAS 置为「已使用」并绑定 `order_no`，关单/退款/解散再把券退回，避免券被重复使用或永久占用。
- **账号**：个人资料（昵称/头像/简介）、收货地址簿（默认地址互斥）、微信登录演示（`POST /api/auth/wechat` 用 mock code 换 `mock-openid`，不依赖真实微信开放平台；生产只需替换成 code2session 并校验 state）。

## 5. 数据库表

29 张表：`t_user`、`t_leader`、`t_shop`、`t_product`、`t_sku`、`t_group_activity`、`t_group_instance`、`t_order`、`t_payment`、`t_stock_log`、`t_pickup_point`、`t_verify_record`、`t_settlement_bill`、`t_settlement_item`、`t_reconcile_record`、`t_refund`、`t_cart_item`、`t_review`、`t_category`、`t_staff`、`t_address`、`t_note`、`t_note_like`、`t_note_favorite`、`t_note_comment`、`t_follow`、`t_coupon`、`t_user_coupon`、`t_idempotent_record`。
完整建表见 [`db/schema.sql`](db/schema.sql)，演示数据见 [`db/seed.sql`](db/seed.sql)。

## 6. 快速开始

```bash
# 1. 起 MySQL(3308) / Redis(6382)，首次启动自动执行 db/schema.sql + db/seed.sql
docker compose up -d

# 2. 构建
mvn -DskipTests package        # 产物：lg-app/target/lg-app-1.0.0.jar
java -jar lg-app/target/lg-app-1.0.0.jar

# 3. 一键冒烟：C 端主链路（登录→下单→支付→成团→核销→结算→对账→401 校验）
./scripts/smoke.sh

# 4. 购物车冒烟：加购→累加/改数量→合计→结算拆单→批次支付→库存分别扣减
./scripts/cart-smoke.sh

# 5. 管理端冒烟：权限隔离→团长审批→活动下架→订单导出→核销记录→账单打款→看板
./scripts/admin-smoke.sh

# 6. 逆向链路冒烟：取消→退款审核通过→退款驳回→已核销禁止退款→越权审核 403
./scripts/reverse-smoke.sh

# 7. 广度冒烟：分类/商品/图片上传/营业状态/员工/自提点/评价/统计/Excel
./scripts/breadth-smoke.sh

# 8. 来单提醒冒烟：管理员建 WebSocket，用户下单支付后应收到广播
node scripts/ws-smoke.mjs

# 9. 社区/营销/账号冒烟：微信登录→资料/地址→社区关注流/点赞/收藏/评论/发布→领券→下单抵扣→关单退券→权限
./scripts/community-smoke.sh

# 10. 异常链路演示（超时关单 / 拼团超时解散退款，会额外占用 8091、8092 端口）
./scripts/demo-lifecycle.sh

# 11. 集成测试（Testcontainers 自动拉起 MySQL 8 + Redis 7，需要本机 Docker）
mvn verify

# 12. 压测：1000 用户 × 3 次并发下单，3000 请求抢 2000 库存（128 并发），验证不超卖
./scripts/loadtest.sh

# 13. 前端（另开终端，后端保持运行）：http://localhost:5173/m/home

# 14. 一键完整回归：逐项重置库后跑 verify + 六个业务冒烟 + 异常链路 + WebSocket + 压测 + E2E
./scripts/full-test.sh
cd frontend && npm install && npm run dev
```

- Swagger UI：<http://localhost:8090/swagger-ui.html>
- 健康检查：<http://localhost:8090/actuator/health>
- 演示账号：短信验证码为「本地回显」（`linkgather.sms.echo-code=true`，直接返回 `devCode`）。
  - 团长/用户：`13800000001`（种子用户 1001，已绑定团长 2001）
  - 平台管理员：`13900000000`（种子用户 1000，`role=1`）
- 五个业务冒烟脚本 + 一个异常链路演示 + 集成测试 + 压测 + 前端 E2E，都已在实际环境中跑通，输出见下文「已验证结果」。

## 7. 前端（Vue 3 用户端 + 管理后台）

仓库内置一个可以完整操作后端全部链路的 Web 前端，面试演示不必再依赖 Swagger 或 curl。

| 端 | 技术 | 说明 |
| --- | --- | --- |
| 用户端 | Vue 3.5 + TypeScript + Element Plus + Vant + Pinia + Vue Router | 桌面网页布局（1200px 版心 + 响应式），首页、社区、拼团详情、购物车、订单、我的、团长中心 |
| 管理后台 | Vue 3.5 + Element Plus 2.9（中文 locale） | 深色侧边栏 + 表格/抽屉/弹窗，覆盖团长、活动、订单、核销、退款、账单、评价、商品分类、员工 9 类能力，并接入来单提醒 |
| 工程 | Vite 6 + TypeScript + Axios | `/api` 代理到 8090；token 存 localStorage，401 自动跳登录 |
| E2E | puppeteer-core + 无头 Chrome | 跑通主链路并产出 24 张截图（含团长开团、社区、优惠券、资料页），同时校验无 console/page 错误 |

目录：

```
frontend/
├── src/api/          # axios 封装、按域拆分的接口、与后端 VO 对齐的类型
├── src/stores/       # Pinia：登录态、角色
├── src/router/       # 用户端 /m/*、管理端 /admin/*，含登录与管理员守卫
├── src/views/user/   # 首页、活动详情、团长中心、社区/笔记详情/发布、优惠券、资料、地址、用户主页、购物车、订单、我的、登录
├── src/views/admin/  # 看板、团长审批、活动巡检、订单、核销、退款、账单、登录
├── src/layouts/      # 用户端桌面顶栏布局、管理端侧边栏布局
└── scripts/e2e.mjs   # 无头浏览器主链路回归 + 截图
```

启动（后端需先按上一节跑起来）：

```bash
cd frontend
npm install          # 若 HOME 不可写，追加 --cache 到工作区目录
npm run dev          # http://localhost:5173/m/home
```

演示账号：用户 `13800000001`、管理员 `13900000000`；开发模式验证码会自动回填，点一次「获取验证码」即可。

| 用户端 | 管理后台 |
| --- | --- |
| ![首页](frontend/docs/screenshots/01-home.png) | ![看板](frontend/docs/screenshots/10-admin-dashboard.png) |
| ![活动详情](frontend/docs/screenshots/03-activity-detail.png) | ![订单管理](frontend/docs/screenshots/13-admin-orders.png) |
| ![社区](frontend/docs/screenshots/19-community.png) | ![评价审核](frontend/docs/screenshots/16-admin-reviews.png) |
| ![团长中心](frontend/docs/screenshots/23-leader-center.png) | ![开团成功](frontend/docs/screenshots/24-leader-created-new-activity.png) |

全部 24 张截图在 `frontend/docs/screenshots/`（首页、活动详情、订单支付、购物车、结算弹窗、订单列表、我的、团长中心、开团成功、社区、笔记详情、优惠券、资料、看板、团长审批、活动巡检、订单、退款、账单、评价、商品、员工等）。

E2E（后端 8090 + 前端 5173 已启动时）：

```bash
node frontend/scripts/e2e.mjs
```

脚本会走一遍：登录 → 活动详情 → 下单 → 支付 → 核销评价 → 加购 → 结算 → 批次支付 → 我的 → 团长中心开团 → 管理员登录 → 6 个管理页，任一 console error 或页面异常即退出码 1。

## 8. 已验证结果

| 场景 | 断言 | 结果 |
| --- | --- | --- |
| 登录 | 短信码登录返回双 token，`/api/users/me` 可访问 | ✅ |
| 下单 | Lua 扣库存 100→99，订单异步落库为「待支付」 | ✅ |
| 支付 | 验签 + 幂等 + 状态机，回调后 `paid=true` 且入团 `memberCount=1` | ✅ |
| 核销 | 6 位核销码核销成功，订单状态 1→2 | ✅ |
| 结算 | 已核销订单汇总：`totalAmount=19.90`，按 5% 分佣 `commission=1.00` | ✅ |
| 对账 | `redisStock=99, dbStock=99, diff=0`，Redis 与流水一致 | ✅ |
| 鉴权 | 无 token 访问订单接口 HTTP 401 | ✅ |
| 超时关单 | 待支付订单到期自动置「已取消」，库存回滚（`DEDUCT` + `ROLLBACK` 两条流水） | ✅ |
| 超时解散 | 1/2 人未成团，拼团置「已解散」、订单「已退款」、库存回滚 | ✅ |
| 单测 | `mvn test` 7 个单测全部通过 | ✅ |
| 管理端鉴权 | 普通用户访问 `/api/admin/orders` 返回 HTTP 403 + `code=2002` | ✅ |
| 团长审批 | 管理员审批时把分佣比例改为 0.08，审批后 `status=1`、`commissionRate=0.08` | ✅ |
| 活动下架 | 管理员强制下架后活动 `status=3`（已停止） | ✅ |
| 订单导出 | CSV 带 UTF-8 BOM、中文表头，包含目标订单号 | ✅ |
| 账单打款 | 管理端确认后账单 `status=1`，重复调用保持幂等 | ✅ |
| 经营看板 | `totalOrders≥3`、`paidAmount≥59.70`、状态分布正常 | ✅ |
| 购物车 | 加购两个活动后条目数 2、合计 69.70；重复加购数量累加封顶 20 | ✅ |
| 结算拆单 | 一次结算按活动拆成 2 单、共用 `batchNo`、合计 49.70 | ✅ |
| 批次支付 | 批次内两笔订单全部 `status=1`；购物车清空；库存分别扣减（A→8、B→9） | ✅ |
| 购物车鉴权 | 未登录访问 `/api/cart` 返回 HTTP 401 | ✅ |
| 取消订单 | 待支付订单取消后 `status=3`、库存回滚、重复取消返回 5002、流水恰好 `DEDUCT+ROLLBACK` 两条 | ✅ |
| 退款通过 | 已支付订单申请退款，管理员审核后退款单 `status=1`、订单 `status=4`、库存回滚、重复审核 5002 | ✅ |
| 退款驳回 | 驳回后退款单 `status=2`，订单仍为已支付，库存与资金不变 | ✅ |
| 已核销拒绝退款 | 核销后订单状态 2，再申请退款返回 `code=5004` | ✅ |
| 退款越权 | 普通用户调用 `/api/admin/refunds/{no}/approve` 返回 HTTP 403 | ✅ |
| 社区关注流 | 关注后能看到对方与自己的笔记，点赞/收藏/评论计数正确 | ✅ |
| 发布笔记 | 新笔记可被详情与热门流读到，作者信息完整 | ✅ |
| 优惠券领取 | Redis + DB 双扣库存，`t_user_coupon` 一人一张，重复领取被拒 | ✅ |
| 下单抵扣 | 满 20 减 5 券：2 件 39.80 抵扣后实付 34.80，订单记录 `couponId/discountAmount` | ✅ |
| 关单退券 | 取消订单后券状态回到未使用，可再次下单 | ✅ |
| 营销越权 | 普通用户创建平台券返回 2002 | ✅ |
| 库存并发（集成测试） | 60 线程抢 20 库存：成功 20、售罄 40、库存 0、`DEDUCT` 流水 20 | ✅ |
| 回调幂等（集成测试） | 5 线程并发重复支付回调：支付单 1 条、幂等记录 1 条、入团 1 次、库存只扣 1 次 | ✅ |
| 拆单支付（集成测试） | 两活动 1+2 件拆 2 单共用 `batchNo`；4 线程并发批次支付只成一次，两单已支付、库存分别扣减 | ✅ |
| 压测 | 1000 用户 × 3 请求（128 并发）抢 2000 库存：成功 2000、售罄 1000、其他错误 0；Redis 库存 0、落库 2000、流水 2000；约 300 req/s | ✅ |
| 前端 E2E | 用户端登录→活动→下单→支付→核销评价→加购→结算→批次支付→我的→团长中心开团，管理端登录→看板/审批/订单/退款/账单/评价/商品/员工，24 张截图，0 console/page error | ✅ |
| 前端构建 | `npx vite build` 通过；桌面网页版用户端与管理端均为 Element Plus，少量 Vant 移动组件按路由分包 | ✅ |
| 评价 | 已核销订单评价成功，重复评价返回 5012；店铺均分 5.0、评价数 1 | ✅ |
| 评价回复/审核 | 团长回复可见；管理员隐藏后 `status=0`，恢复后重新展示 | ✅ |
| 分类与商品 | 新建/改名/禁用分类后可见分类 2 个；商品描述更新、上下架生效 | ✅ |
| 图片与营业状态 | 上传 PNG 返回 `/uploads/xxx.png` 且可匿名访问；店铺休息中 `businessStatus=0` | ✅ |
| 员工与自提点 | 添加核销员成功；新建自提点后列表 2 个 | ✅ |
| 统计与导出 | 7 天趋势返回 7 个点、热销商品 ≥1；Excel 返回 xlsx Content-Type 且约 3.5KB | ✅ |
| 来单提醒 | WebSocket 握手成功，支付后收到 `{type:"order.paid",orderNo,...}` 广播 | ✅ |

## 9. 接口一览

| 模块 | 方法与路径 | 说明 |
| --- | --- | --- |
| 认证 | `POST /api/auth/sms-code?phone=` | 发验证码（含 60s 频控） |
| | `POST /api/auth/login` | 登录/自动注册，返回双 token |
| | `POST /api/auth/refresh` | 刷新并轮换 refresh token |
| | `POST /api/auth/logout` | 拉黑当前 access token |
| 用户 | `GET /api/users/me` | 当前用户（手机号脱敏） |
| 团长 | `POST /api/leaders/apply`、`GET /api/leaders/me` | 入驻申请 / 查看状态 |
| 店铺 | `GET /api/shops/{id}`、`GET /api/shops/nearby?longitude&latitude&radiusKm&limit`、`POST /api/shops` | 详情 / GEO 附近 / 开店（团长） |
| 商品 | `GET /api/products/{id}`、`GET /api/products?shopId&page&size`、`POST /api/products` | 详情 / 分页 / 上架（团长） |
| 活动 | `POST /api/activities`、`GET /api/activities/{id}`、`GET /api/activities?status&page&size`、`GET /api/activities/hot`、`POST /api/activities/{id}/stop` | 开团 / 详情 / 列表 / 热度榜 / 停止 |
| 库存 | `GET /api/inventory/activities/{activityId}/stock?skuId` | 实时剩余库存 |
| 购物车 | `GET /api/cart`、`POST /api/cart`、`PUT /api/cart/{id}`、`DELETE /api/cart/{id}`、`DELETE /api/cart/checked`、`POST /api/cart/checkout` | 列表 / 加购 / 改数量与勾选 / 删除 / 清空勾选 / 结算（按活动拆单） |
| 订单 | `POST /api/orders`、`GET /api/orders/{orderNo}`、`GET /api/orders?page&size`、`POST /api/orders/{orderNo}/pay`、`POST /api/orders/batch/{batchNo}/pay`、`POST /api/orders/{orderNo}/cancel` | 下单 / 详情 / 我的订单 / 模拟支付 / 批次支付 / 取消待支付订单 |
| 退款 | `POST /api/orders/{orderNo}/refund`、`GET /api/refunds?status&page&size`、`GET /api/refunds/{refundNo}` | 申请退款（已支付未核销）/ 我的退款单 / 详情 |
| 支付 | `POST /api/pay/callback` | 支付回调（验签 + 幂等） |
| 拼团 | `GET /api/groups/activities/{activityId}` | 当前拼团进度 |
| 自提点 | `GET /api/pickup-points?shopId=`、`GET /api/pickup-points/{id}` | 列表 / 详情 |
| 核销 | `POST /api/verify` | 团长核销 6 位码 |
| 结算 | `POST /api/settlement/bills?period=yyyy-MM`、`GET /api/settlement/bills`、`GET /api/settlement/bills/{billNo}`、`POST /api/settlement/bills/{billNo}/settle` | 生成 / 列表 / 详情 / 结算 |
| 对账 | `POST /api/reconcile/activities/{activityId}`、`GET /api/reconcile/activities/{activityId}` | 触发对账 / 历史记录 |
| 管理端·团长 | `GET /api/admin/leaders?status&page&size`、`POST /api/admin/leaders/{id}/approve?commissionRate=`、`POST /api/admin/leaders/{id}/reject` | 审核列表 / 通过并核定分佣 / 驳回 |
| 管理端·活动 | `GET /api/admin/activities?status&shopId&page&size`、`POST /api/admin/activities/{id}/stop` | 全平台巡检 / 强制下架 |
| 管理端·订单 | `GET /api/admin/orders?status&orderNo&userId&page&size`、`GET /api/admin/orders/{orderNo}`、`GET /api/admin/orders/export.csv` | 查询 / 详情 / CSV 导出（UTF-8 BOM，最多 5000 行） |
| 管理端·核销 | `GET /api/admin/verify-records?page&size` | 核销流水 |
| 管理端·结算 | `GET /api/admin/settlement/bills?status&page&size`、`POST /api/admin/settlement/bills/{billNo}/settle` | 账单列表 / 确认打款 |
| 管理端·退款 | `GET /api/admin/refunds?status&page&size`、`POST /api/admin/refunds/{refundNo}/approve`、`POST /api/admin/refunds/{refundNo}/reject` | 退款审核列表 / 通过（退款+回滚库存）/ 驳回 |
| 管理端·看板 | `GET /api/admin/stats/overview`、`GET /api/admin/stats/sales?days=7`、`GET /api/admin/stats/top-products?limit=10` | 经营概览 / 成交趋势 / 热销商品 |
| 管理端·导出 | `GET /api/admin/orders/export.csv`、`GET /api/admin/orders/export.xlsx` | CSV（BOM）/ Excel（POI） |
| 评价 | `POST /api/orders/{orderNo}/review`、`GET /api/shops/{shopId}/reviews`、`GET /api/products/{productId}/reviews`、`GET /api/reviews/mine`、`POST /api/reviews/{id}/reply` | 提交评价 / 店铺评价 / 商品评价 / 我的评价 / 回复 |
| 管理端·评价 | `GET /api/admin/reviews?status`、`POST /api/admin/reviews/{id}/hide`、`POST /api/admin/reviews/{id}/show` | 评价审核 / 隐藏 / 恢复 |
| 分类 | `GET /api/categories?shopId=`、`POST /api/categories`、`PUT /api/categories/{id}`、`DELETE /api/categories/{id}` | 分类管理（管理员可跨店） |
| 员工 | `GET /api/staff?shopId=`、`POST /api/staff`、`DELETE /api/staff/{id}` | 员工列表 / 添加（按手机号） / 停用 |
| 商品经营 | `GET /api/products/manage`、`PUT /api/products/{id}`、`POST /api/products/{id}/status?status=` | 商家商品列表 / 编辑 / 上下架 |
| 店铺经营 | `POST /api/shops/{id}/business?status=`、`POST /api/files` | 营业状态切换 / 图片上传 |
| 自提点管理 | `POST /api/pickup-points`、`PUT /api/pickup-points/{id}`、`DELETE /api/pickup-points/{id}` | 团长维护自提点 |
| 来单提醒 | `WS /ws/orders?token=` | 支付成功广播 `order.paid` |
| 社区 | `POST /api/notes`、`GET /api/notes/feed`、`GET /api/notes/hot`、`GET /api/notes/{id}`、`GET /api/notes/user/{userId}`、`POST /api/notes/{id}/like`、`POST /api/notes/{id}/favorite`、`GET/POST /api/notes/{id}/comments` | 发布 / 关注流 / 热门 / 详情 / 用户笔记 / 点赞 / 收藏 / 评论 |
| 社交 | `GET /api/users/{id}/profile`、`POST /api/users/{id}/follow`、`GET /api/users/{id}/followers`、`GET /api/users/{id}/following` | 主页 / 关注 / 粉丝 / 关注列表 |
| 优惠券 | `GET /api/coupons?shopId=`、`POST /api/coupons`、`POST /api/coupons/{id}/claim`、`GET /api/coupons/mine`、`GET /api/coupons/available?shopId&amount` | 可领券 / 建券（管理员或团长）/ 领取 / 我的券 / 下单可用券 |
| 账号 | `PUT /api/users/me`、`POST /api/auth/wechat`、`GET/POST/PUT/DELETE /api/addresses` | 资料 / 微信登录（mock）/ 地址簿 |

管理端鉴权模型：`t_user.role`（`0` 普通用户、`1` 平台管理员），每个管理端接口都调用 `AdminService.requireAdmin` 二次校验（不依赖前端隐藏菜单）；`/api/admin/**` 不在登录白名单内，未登录直接 401，非管理员 403。白名单只对读请求放行，`POST /api/shops`、`POST /api/products` 这类写接口仍要求登录。

统一响应：`{ "code": 0, "message": "ok", "data": ... }`；业务错误码见 `ResultCode`，鉴权失败返回 HTTP 401、无权限 403。

## 10. 测试

一键回归：`./scripts/full-test.sh`（每项前重置数据库，逐项打印 ok/fail，最后汇总；只跑某一项可用 `ONLY='E2E' ./scripts/full-test.sh`）。


```bash
mvn test      # 单元测试，秒级
mvn verify    # 单元测试 + 集成测试（Testcontainers，需要 Docker）
./scripts/loadtest.sh   # HTTP 压测
```

**单元测试（7 个用例）**

- `SnowflakeIdGeneratorTest`：单线程单调递增、多机器不冲突。
- `PaySignerTest`：签名/验签、金额与订单号篡改、过期回调、空签名、换密钥。

**集成测试（3 个，`lg-app/src/test/java/com/linkgather/app/`）**

用 Testcontainers 拉起真实的 MySQL 8 与 Redis 7（建表/种子数据直接复用 `db/schema.sql`、`db/seed.sql`），不 mock 存储：

- `StockConcurrencyIT`：60 线程抢 20 库存，验证 Lua 扣减 + 流水唯一键在真实并发下不超卖。
- `PaymentIdempotencyIT`：同一 `payNo` 的回调被 5 个线程并发重放，验证「支付单 + 幂等记录 + 入团 + 库存」都只生效一次。
- `CartCheckoutIT`：两个活动加购后结算拆单、共享 `batchNo`，4 线程并发批次支付，验证只支付一次、库存分别扣减。

**压测（`scripts/loadtest.sh`）**

团长开一个库存 2000 的活动，1000 个用户各并发 3 次下单（128 并发），期望 2000 成功、1000 售罄（`code=4005`）、0 个其他错误；结束后核对 Redis 库存、订单落库数与 `DEDUCT` 流水都精确等于 2000。下单阶段实测约 **300 req/s**、耗时约 10s，无超卖。

## 11. 面试讲点（按 STAR 组织）

1. **S（背景）**：黑马点评只覆盖「内容 + 优惠券」，交易链路浅；我把它改造成社区团购，补全「下单 → 支付 → 成团 → 核销 → 分佣」的完整闭环。
2. **T（问题）**：拼团有并发入团、限时关单、超时解散退款、库存与缓存一致性、支付回调幂等这几类真实难点。
3. **A（行动）**：
   - 库存用 Lua 原子扣减 + 流水表唯一键，再加对账任务，把「不超卖」变成可验证的；
   - 下单主链路只做「校验 + 扣库存 + 发事件」，落库异步化，用 Redis Stream 消费组 + pending + 死信保证不丢；
   - 关单用 Redisson 延迟队列，拼团用 `FOR UPDATE` + CAS 状态机，回调重复用唯一键幂等；
   - 缓存用多级 + 逻辑过期 + 互斥重建，布隆防穿透；热点活动读请求基本不落 DB；
   - 购物车结算没有改「头/明细」结构，而是按活动拆单 + `batch_no` 批次支付：因为退款与解散以团为单位，拆单能让每张订单的生命周期保持独立；
   - 管理端单独建了权限模型（`role=1` + 每个接口 `requireAdmin` 二次校验），并修掉一个真实问题：白名单按路径前缀放行会把 `POST /api/shops` 也放成匿名，导致拿不到登录用户。
4. **R（结果）**：`scripts/smoke.sh` 跑通 C 端全链路，`scripts/admin-smoke.sh` 覆盖管理端 7 类场景，`scripts/reverse-smoke.sh` 覆盖取消/退款/驳回/核销保护/越权，`scripts/cart-smoke.sh` 覆盖加购/累加/拆单/批次支付，`scripts/demo-lifecycle.sh` 覆盖超时关单与解散退款；库存、账单、对账数据可核对；单测覆盖签名与 ID 生成，集成测试用 Testcontainers 在真实 MySQL/Redis 上验证并发扣减与回调幂等，压测 3000 个请求（128 并发）抢 2000 库存无超卖（约 300 req/s）。

## 12. 后续可扩展

- 把 Redis Stream 换成 RocketMQ：事务消息解决「扣库存成功但事件没发出去」，消费重试与死信更成熟。
- 定时任务迁 XXL-Job：多实例部署时不会重复执行。
- 加 Sentinel：下单接口按用户/活动维度限流，活动详情降级返回旧缓存。
- 接入 Micrometer + Prometheus：库存扣减失败率、事件积压、关单延迟做成看板。
- 订单表到千万级后按 `user_id` 分库分表，活动和库存仍按活动维度分片。
