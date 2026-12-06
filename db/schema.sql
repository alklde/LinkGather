-- LinkGather 社区团购 · 表结构
SET NAMES utf8mb4;

CREATE DATABASE IF NOT EXISTS linkgather DEFAULT CHARSET utf8mb4 COLLATE utf8mb4_general_ci;
USE linkgather;

DROP TABLE IF EXISTS t_user;
CREATE TABLE t_user (
    id          BIGINT       NOT NULL COMMENT '雪花 id',
    phone       VARCHAR(20)  NOT NULL COMMENT '手机号',
    nickname    VARCHAR(50)  NOT NULL,
    avatar      VARCHAR(255) DEFAULT NULL,
    bio         VARCHAR(200) DEFAULT NULL COMMENT '个人简介',
    openid      VARCHAR(64)  DEFAULT NULL COMMENT '微信 openid（演示为 mock）',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1 正常 0 禁用',
    role        TINYINT      NOT NULL DEFAULT 0 COMMENT '0 普通用户 1 平台管理员',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_phone (phone),
    UNIQUE KEY uk_openid (openid)
) ENGINE = InnoDB COMMENT '用户';

DROP TABLE IF EXISTS t_leader;
CREATE TABLE t_leader (
    id              BIGINT        NOT NULL,
    user_id         BIGINT        NOT NULL,
    real_name       VARCHAR(50)   NOT NULL,
    phone           VARCHAR(20)   NOT NULL,
    commission_rate DECIMAL(5, 4) NOT NULL DEFAULT 0.0500 COMMENT '分佣比例',
    status          TINYINT       NOT NULL DEFAULT 0 COMMENT '0 待审核 1 通过 2 驳回',
    create_time     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user (user_id)
) ENGINE = InnoDB COMMENT '团长';

DROP TABLE IF EXISTS t_shop;
CREATE TABLE t_shop (
    id          BIGINT        NOT NULL,
    leader_id   BIGINT        NOT NULL,
    name        VARCHAR(100)  NOT NULL,
    logo        VARCHAR(255)  DEFAULT NULL,
    address     VARCHAR(200)  NOT NULL,
    longitude   DECIMAL(10, 6) DEFAULT NULL,
    latitude    DECIMAL(10, 6) DEFAULT NULL,
    status      TINYINT       NOT NULL DEFAULT 1,
    business_status TINYINT   NOT NULL DEFAULT 1 COMMENT '0 休息中 1 营业中',
    create_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_leader (leader_id)
) ENGINE = InnoDB COMMENT '店铺';

DROP TABLE IF EXISTS t_category;
CREATE TABLE t_category (
    id          BIGINT       NOT NULL,
    shop_id     BIGINT       NOT NULL,
    name        VARCHAR(50)  NOT NULL,
    sort        INT          NOT NULL DEFAULT 0,
    status      TINYINT      NOT NULL DEFAULT 1,
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_shop_name (shop_id, name),
    KEY idx_shop (shop_id, sort)
) ENGINE = InnoDB COMMENT '商品分类';

DROP TABLE IF EXISTS t_product;
CREATE TABLE t_product (
    id          BIGINT         NOT NULL,
    shop_id     BIGINT         NOT NULL,
    name        VARCHAR(100)   NOT NULL,
    category    VARCHAR(50)    NOT NULL DEFAULT 'other',
    category_id BIGINT         DEFAULT NULL,
    main_image  VARCHAR(255)   DEFAULT NULL,
    price       DECIMAL(10, 2) NOT NULL COMMENT '展示价（最低 sku 价）',
    description VARCHAR(500)   DEFAULT NULL,
    status      TINYINT        NOT NULL DEFAULT 1,
    create_time DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_shop (shop_id),
    KEY idx_category (category_id)
) ENGINE = InnoDB COMMENT '商品';

DROP TABLE IF EXISTS t_sku;
CREATE TABLE t_sku (
    id          BIGINT         NOT NULL,
    product_id  BIGINT         NOT NULL,
    name        VARCHAR(100)   NOT NULL,
    price       DECIMAL(10, 2) NOT NULL,
    status      TINYINT        NOT NULL DEFAULT 1,
    create_time DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_product (product_id)
) ENGINE = InnoDB COMMENT 'SKU';

DROP TABLE IF EXISTS t_group_activity;
CREATE TABLE t_group_activity (
    id             BIGINT         NOT NULL,
    shop_id        BIGINT         NOT NULL,
    product_id     BIGINT         NOT NULL,
    sku_id         BIGINT         NOT NULL,
    title          VARCHAR(100)   NOT NULL,
    group_price    DECIMAL(10, 2) NOT NULL,
    origin_price   DECIMAL(10, 2) NOT NULL,
    target_members INT            NOT NULL COMMENT '成团人数',
    total_stock    INT            NOT NULL COMMENT '活动总库存',
    start_time     DATETIME       NOT NULL,
    end_time       DATETIME       NOT NULL,
    status         TINYINT        NOT NULL DEFAULT 1 COMMENT '0 未开始 1 进行中 2 已结束 3 已停止',
    heat           INT            NOT NULL DEFAULT 0,
    create_time    DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time    DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_status_time (status, end_time),
    KEY idx_shop (shop_id)
) ENGINE = InnoDB COMMENT '团购活动';

DROP TABLE IF EXISTS t_group_instance;
CREATE TABLE t_group_instance (
    id             BIGINT   NOT NULL,
    activity_id    BIGINT   NOT NULL,
    target_members INT      NOT NULL,
    member_count   INT      NOT NULL DEFAULT 0,
    status         TINYINT  NOT NULL DEFAULT 0 COMMENT '0 拼团中 1 已成团 2 已解散',
    deadline       DATETIME NOT NULL,
    success_time   DATETIME DEFAULT NULL,
    dissolve_time  DATETIME DEFAULT NULL,
    version        INT      NOT NULL DEFAULT 0,
    create_time    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_activity (activity_id),
    KEY idx_status_deadline (status, deadline)
) ENGINE = InnoDB COMMENT '拼团实例';

DROP TABLE IF EXISTS t_order;
CREATE TABLE t_order (
    id               BIGINT         NOT NULL,
    order_no         VARCHAR(32)    NOT NULL,
    batch_no         VARCHAR(32)    DEFAULT NULL COMMENT '结算批次号，购物车一次结算共用',
    user_id          BIGINT         NOT NULL,
    activity_id      BIGINT         NOT NULL,
    group_instance_id BIGINT        DEFAULT NULL,
    sku_id           BIGINT         NOT NULL,
    quantity         INT            NOT NULL DEFAULT 1,
    amount           DECIMAL(10, 2) NOT NULL COMMENT '实付金额（已减优惠）',
    coupon_id        BIGINT         DEFAULT NULL COMMENT '使用的优惠券',
    discount_amount  DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '优惠金额',
    status           TINYINT        NOT NULL DEFAULT 0 COMMENT '0 待支付 1 已支付 2 已核销 3 已取消 4 已退款',
    pay_time         DATETIME       DEFAULT NULL,
    verify_code      VARCHAR(32)    DEFAULT NULL,
    verify_time      DATETIME       DEFAULT NULL,
    close_time       DATETIME       DEFAULT NULL,
    version          INT            NOT NULL DEFAULT 0,
    create_time      DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time      DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no),
    KEY idx_user (user_id, create_time),
    KEY idx_activity (activity_id, status),
    KEY idx_group (group_instance_id),
    KEY idx_verify_code (verify_code),
    KEY idx_batch (batch_no)
) ENGINE = InnoDB COMMENT '订单';

DROP TABLE IF EXISTS t_cart_item;
CREATE TABLE t_cart_item (
    id          BIGINT   NOT NULL,
    user_id     BIGINT   NOT NULL,
    activity_id BIGINT   NOT NULL,
    quantity    INT      NOT NULL DEFAULT 1,
    checked     TINYINT  NOT NULL DEFAULT 1 COMMENT '1 勾选 0 未勾选',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_activity (user_id, activity_id),
    KEY idx_user (user_id)
) ENGINE = InnoDB COMMENT '购物车';

DROP TABLE IF EXISTS t_review;
CREATE TABLE t_review (
    id          BIGINT       NOT NULL,
    order_no    VARCHAR(32)  NOT NULL,
    user_id     BIGINT       NOT NULL,
    shop_id     BIGINT       NOT NULL,
    product_id  BIGINT       NOT NULL,
    activity_id BIGINT       NOT NULL,
    rating      TINYINT      NOT NULL COMMENT '1-5 星',
    content     VARCHAR(500) DEFAULT NULL,
    images      VARCHAR(1000) DEFAULT NULL COMMENT '逗号分隔图片地址',
    anonymous   TINYINT      NOT NULL DEFAULT 0,
    reply       VARCHAR(500) DEFAULT NULL COMMENT '商家回复',
    reply_time  DATETIME     DEFAULT NULL,
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '0 隐藏 1 显示',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order (order_no),
    KEY idx_shop (shop_id, status, create_time),
    KEY idx_product (product_id, status, create_time),
    KEY idx_user (user_id)
) ENGINE = InnoDB COMMENT '订单评价';

DROP TABLE IF EXISTS t_payment;
CREATE TABLE t_payment (
    id            BIGINT         NOT NULL,
    pay_no        VARCHAR(32)    NOT NULL,
    order_no      VARCHAR(32)    NOT NULL,
    amount        DECIMAL(10, 2) NOT NULL,
    channel       VARCHAR(20)    NOT NULL DEFAULT 'mock',
    status        TINYINT        NOT NULL DEFAULT 0 COMMENT '0 待支付 1 成功',
    callback_time DATETIME       DEFAULT NULL,
    create_time   DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_pay_no (pay_no),
    UNIQUE KEY uk_order_no (order_no)
) ENGINE = InnoDB COMMENT '支付单';

DROP TABLE IF EXISTS t_refund;
CREATE TABLE t_refund (
    id          BIGINT         NOT NULL,
    refund_no   VARCHAR(32)    NOT NULL,
    order_no    VARCHAR(32)    NOT NULL,
    user_id     BIGINT         NOT NULL,
    amount      DECIMAL(10, 2) NOT NULL,
    reason      VARCHAR(200)   DEFAULT NULL,
    status      TINYINT        NOT NULL DEFAULT 0 COMMENT '0 待审核 1 已退款 2 已驳回',
    audit_by    BIGINT         DEFAULT NULL,
    audit_time  DATETIME       DEFAULT NULL,
    create_time DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_refund_no (refund_no),
    UNIQUE KEY uk_order_no (order_no),
    KEY idx_status (status)
) ENGINE = InnoDB COMMENT '退款单';

DROP TABLE IF EXISTS t_stock_log;
CREATE TABLE t_stock_log (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    activity_id BIGINT      NOT NULL,
    sku_id      BIGINT      NOT NULL,
    order_no    VARCHAR(32) NOT NULL,
    delta       INT         NOT NULL COMMENT '负数扣减，正数回滚',
    type        VARCHAR(20) NOT NULL COMMENT 'DEDUCT / ROLLBACK',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_type (order_no, type),
    KEY idx_activity (activity_id, create_time)
) ENGINE = InnoDB COMMENT '库存流水，对账依据';

DROP TABLE IF EXISTS t_pickup_point;
CREATE TABLE t_pickup_point (
    id          BIGINT         NOT NULL,
    shop_id     BIGINT         NOT NULL,
    name        VARCHAR(100)   NOT NULL,
    address     VARCHAR(200)   NOT NULL,
    longitude   DECIMAL(10, 6) NOT NULL,
    latitude    DECIMAL(10, 6) NOT NULL,
    status      TINYINT        NOT NULL DEFAULT 1,
    create_time DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_shop (shop_id)
) ENGINE = InnoDB COMMENT '自提点';

DROP TABLE IF EXISTS t_staff;
CREATE TABLE t_staff (
    id          BIGINT       NOT NULL,
    user_id     BIGINT       NOT NULL,
    shop_id     BIGINT       NOT NULL,
    name        VARCHAR(50)  NOT NULL,
    role        TINYINT      NOT NULL DEFAULT 2 COMMENT '1 店长 2 核销员',
    status      TINYINT      NOT NULL DEFAULT 1,
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user (user_id),
    KEY idx_shop (shop_id)
) ENGINE = InnoDB COMMENT '店铺员工';

DROP TABLE IF EXISTS t_verify_record;
CREATE TABLE t_verify_record (
    id          BIGINT      NOT NULL,
    order_no    VARCHAR(32) NOT NULL,
    verify_code VARCHAR(32) NOT NULL,
    operator_id BIGINT      NOT NULL,
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order (order_no)
) ENGINE = InnoDB COMMENT '核销记录';

DROP TABLE IF EXISTS t_settlement_bill;
CREATE TABLE t_settlement_bill (
    id              BIGINT         NOT NULL,
    bill_no         VARCHAR(32)    NOT NULL,
    leader_id       BIGINT         NOT NULL,
    period_start    DATE           NOT NULL,
    period_end      DATE           NOT NULL,
    order_count     INT            NOT NULL DEFAULT 0,
    total_amount    DECIMAL(12, 2) NOT NULL DEFAULT 0,
    commission_rate DECIMAL(5, 4)  NOT NULL,
    commission      DECIMAL(12, 2) NOT NULL DEFAULT 0,
    status          TINYINT        NOT NULL DEFAULT 0 COMMENT '0 待结算 1 已结算',
    create_time     DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_bill_no (bill_no),
    UNIQUE KEY uk_leader_period (leader_id, period_start, period_end)
) ENGINE = InnoDB COMMENT '结算账单';

DROP TABLE IF EXISTS t_settlement_item;
CREATE TABLE t_settlement_item (
    id          BIGINT         NOT NULL,
    bill_id     BIGINT         NOT NULL,
    order_no    VARCHAR(32)    NOT NULL,
    amount      DECIMAL(10, 2) NOT NULL,
    commission  DECIMAL(10, 2) NOT NULL,
    create_time DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_bill_order (bill_id, order_no)
) ENGINE = InnoDB COMMENT '结算明细';

DROP TABLE IF EXISTS t_reconcile_record;
CREATE TABLE t_reconcile_record (
    id           BIGINT   NOT NULL,
    activity_id  BIGINT   NOT NULL,
    redis_stock  INT      NOT NULL,
    db_stock     INT      NOT NULL,
    diff         INT      NOT NULL,
    create_time  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_activity (activity_id)
) ENGINE = InnoDB COMMENT '库存对账记录';

DROP TABLE IF EXISTS t_idempotent_record;
CREATE TABLE t_idempotent_record (
    id          BIGINT       NOT NULL,
    biz_key     VARCHAR(128) NOT NULL,
    biz_type    VARCHAR(32)  NOT NULL,
    status      TINYINT      NOT NULL DEFAULT 1,
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_biz_key (biz_key)
) ENGINE = InnoDB COMMENT '幂等记录（资金/回调类操作落库兜底）';


-- 收货/联系地址（账号资料的一部分；到店自提不依赖它，但账号体系需要）
CREATE TABLE IF NOT EXISTS t_address (
    id          BIGINT      NOT NULL,
    user_id     BIGINT      NOT NULL,
    receiver    VARCHAR(50) NOT NULL,
    phone       VARCHAR(20) NOT NULL,
    province    VARCHAR(50) DEFAULT NULL,
    city        VARCHAR(50) DEFAULT NULL,
    district    VARCHAR(50) DEFAULT NULL,
    detail      VARCHAR(200) NOT NULL,
    is_default  TINYINT     NOT NULL DEFAULT 0,
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_user (user_id)
) ENGINE = InnoDB COMMENT '收货地址';

-- 点评社区：探店笔记
CREATE TABLE IF NOT EXISTS t_note (
    id            BIGINT       NOT NULL,
    user_id       BIGINT       NOT NULL,
    title         VARCHAR(100) NOT NULL,
    content       TEXT         NOT NULL,
    images        VARCHAR(1000) DEFAULT NULL COMMENT '逗号分隔图片 URL',
    shop_id       BIGINT       DEFAULT NULL,
    activity_id   BIGINT       DEFAULT NULL,
    like_count    INT          NOT NULL DEFAULT 0,
    favorite_count INT         NOT NULL DEFAULT 0,
    comment_count INT          NOT NULL DEFAULT 0,
    view_count    INT          NOT NULL DEFAULT 0,
    status        TINYINT      NOT NULL DEFAULT 1 COMMENT '1 正常 0 隐藏',
    create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_user (user_id, id),
    KEY idx_status_time (status, id)
) ENGINE = InnoDB COMMENT '探店笔记';

CREATE TABLE IF NOT EXISTS t_note_like (
    id          BIGINT   NOT NULL,
    note_id     BIGINT   NOT NULL,
    user_id     BIGINT   NOT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_note_user (note_id, user_id)
) ENGINE = InnoDB COMMENT '笔记点赞';

CREATE TABLE IF NOT EXISTS t_note_favorite (
    id          BIGINT   NOT NULL,
    note_id     BIGINT   NOT NULL,
    user_id     BIGINT   NOT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_note_user (note_id, user_id)
) ENGINE = InnoDB COMMENT '笔记收藏';

CREATE TABLE IF NOT EXISTS t_note_comment (
    id          BIGINT   NOT NULL,
    note_id     BIGINT   NOT NULL,
    user_id     BIGINT   NOT NULL,
    content     VARCHAR(500) NOT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_note (note_id, id)
) ENGINE = InnoDB COMMENT '笔记评论';

CREATE TABLE IF NOT EXISTS t_follow (
    id             BIGINT   NOT NULL,
    user_id        BIGINT   NOT NULL,
    follow_user_id BIGINT   NOT NULL,
    create_time    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_follow (user_id, follow_user_id),
    KEY idx_followed (follow_user_id)
) ENGINE = InnoDB COMMENT '关注关系';

-- 营销：优惠券模板与用户券
CREATE TABLE IF NOT EXISTS t_coupon (
    id          BIGINT       NOT NULL,
    shop_id     BIGINT       DEFAULT NULL COMMENT 'NULL 表示平台券',
    title       VARCHAR(100) NOT NULL,
    type        TINYINT      NOT NULL DEFAULT 1 COMMENT '1 满减 2 折扣',
    threshold   DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    amount      DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '满减金额',
    discount    DECIMAL(5,2) DEFAULT NULL COMMENT '折扣率，如 0.85',
    stock       INT          NOT NULL DEFAULT 0,
    total       INT          NOT NULL DEFAULT 0,
    begin_time  DATETIME     NOT NULL,
    end_time    DATETIME     NOT NULL,
    status      TINYINT      NOT NULL DEFAULT 1,
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_shop (shop_id, status)
) ENGINE = InnoDB COMMENT '优惠券模板';

CREATE TABLE IF NOT EXISTS t_user_coupon (
    id          BIGINT   NOT NULL,
    user_id     BIGINT   NOT NULL,
    coupon_id   BIGINT   NOT NULL,
    status      TINYINT  NOT NULL DEFAULT 0 COMMENT '0 未使用 1 已使用 2 已过期',
    order_no    VARCHAR(32) DEFAULT NULL,
    expire_time DATETIME NOT NULL,
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_coupon (user_id, coupon_id),
    KEY idx_order (order_no),
    KEY idx_user_status (user_id, status)
) ENGINE = InnoDB COMMENT '用户优惠券';
