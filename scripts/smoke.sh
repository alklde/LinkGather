#!/usr/bin/env bash
# 端到端冒烟：登录 → 活动 → 下单 → 支付 → 成团 → 核销 → 结算 → 对账
# 前置：docker compose up -d && mvn package
set -uo pipefail
cd "$(dirname "$0")/.."

BASE=${BASE:-http://localhost:8090}
LOG=runs/app.log
mkdir -p runs

if ! curl -sf "$BASE/actuator/health" >/dev/null 2>&1; then
  echo "[boot] 启动应用..."
  java -jar lg-app/target/lg-app-1.0.0.jar > "$LOG" 2>&1 &
  APP_PID=$!
  trap 'kill $APP_PID 2>/dev/null; wait $APP_PID 2>/dev/null' EXIT
  for _ in $(seq 1 60); do
    curl -sf "$BASE/actuator/health" >/dev/null 2>&1 && break
    sleep 2
  done
fi

jqget() { python3 -c "import sys,json;d=json.load(sys.stdin);print($1)"; }

echo "== 1. 短信验证码 + 登录（团长 13800000001）"
# 同一手机号 60 秒内只能发一次验证码：被频控时等待重试，保证脚本可连续回归
for attempt in 0 1; do
  CODE=$(curl -s -X POST "$BASE/api/auth/sms-code?phone=13800000001" | jqget 'd.get("data",{}).get("devCode","")' 2>/dev/null)
  [ -n "$CODE" ] && break
  [ "$attempt" = "0" ] && { echo "  [warn] 验证码被频控，等待 61s 重试"; sleep 61; }
done
[ -z "$CODE" ] && { echo "[fail] 无法获取验证码"; exit 1; }
LOGIN=$(curl -s -X POST "$BASE/api/auth/login" -H 'Content-Type: application/json' \
  -d "{\"phone\":\"13800000001\",\"code\":\"$CODE\"}")
TOKEN=$(echo "$LOGIN" | jqget 'd.get("data",{}).get("accessToken","")' 2>/dev/null || echo "")
echo "$LOGIN" | head -c 240; echo
[ -z "$TOKEN" ] && { echo "[fail] 登录失败"; exit 1; }

echo "== 2. 活动详情（静态信息走缓存，库存实时读 Redis）"
curl -s "$BASE/api/activities/6001"; echo

echo "== 3. 提交订单（Redis Lua 扣库存 + 事件异步落库）"
ORDER=$(curl -s -X POST "$BASE/api/orders" -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"activityId":6001,"quantity":1}')
echo "$ORDER"
ORDER_NO=$(echo "$ORDER" | jqget 'd["data"]["orderNo"]')
sleep 2

echo "== 4. 查询订单（消费者应已落库）"
curl -s "$BASE/api/orders/$ORDER_NO" -H "Authorization: Bearer $TOKEN"; echo

echo "== 5. 模拟支付（验签 + 幂等 + 状态机 + 入团）"
curl -s -X POST "$BASE/api/orders/$ORDER_NO/pay" -H "Authorization: Bearer $TOKEN"; echo
curl -s "$BASE/api/groups/activities/6001"; echo

echo "== 6. 核销（团长扫码）"
VERIFY_CODE=$(curl -s "$BASE/api/orders/$ORDER_NO" -H "Authorization: Bearer $TOKEN" | jqget 'd["data"]["verifyCode"]')
echo "verifyCode=$VERIFY_CODE"
curl -s -X POST "$BASE/api/verify" -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d "{\"code\":\"$VERIFY_CODE\"}"; echo

echo "== 7. 结算账单（按已核销订单 + 团长分佣比例）"
curl -s -X POST "$BASE/api/settlement/bills?period=$(date +%Y-%m)" -H "Authorization: Bearer $TOKEN"; echo

echo "== 8. 库存对账"
curl -s -X POST "$BASE/api/reconcile/activities/6001" -H "Authorization: Bearer $TOKEN"; echo

echo "== 9. 鉴权保护校验：无 token 访问订单接口应 401"
NOAUTH=$(curl -s -w "\nhttp=%{http_code}" "$BASE/api/orders/$ORDER_NO")
echo "$NOAUTH"
echo "$NOAUTH" | grep -q "http=401" && echo "[ok] 未登录返回 401" || echo "[fail] 未登录未返回 401"

echo "== 冒烟结束"
