#!/usr/bin/env bash
# 演示两条异常链路：
#   A. 待支付超时 → 延迟队列关单 → 回滚库存
#   B. 拼团超时未成团 → 解散 → 退款 → 回滚库存
# A 用 --linkgather.trade.pay-timeout-minutes=0 把 30 分钟窗口压缩为立即；
# B 用默认配置，只把 demo 用的拼团实例 deadline 改到过去，触发 GroupDissolveJob。
set -uo pipefail
cd "$(dirname "$0")/.."

mkdir -p runs
jqget() { python3 -c "import sys,json;d=json.load(sys.stdin);print($1)"; }
FAIL=0
token_of() {
  local base=$1 phone=$2 code token
  for attempt in 0 1; do
    code=$(curl -s -X POST "$base/api/auth/sms-code?phone=$phone" \
      | jqget 'd.get("data",{}).get("devCode","")' 2>/dev/null)
    if [ -n "$code" ]; then break; fi
    # 同手机号 60s 频控：等一个窗口再取一次
    [ "$attempt" = "0" ] && { echo "  [warn] $phone 验证码被频控，等待 61s 重试" >&2; sleep 61; }
  done
  if [ -z "$code" ]; then echo "[fail] 无法获取验证码：$phone" >&2; return 1; fi
  token=$(curl -s -X POST "$base/api/auth/login" -H 'Content-Type: application/json' \
    -d "{\"phone\":\"$phone\",\"code\":\"$code\"}" | jqget 'd.get("data",{}).get("accessToken","")' 2>/dev/null)
  if [ -z "$token" ]; then echo "[fail] 登录失败：$phone" >&2; return 1; fi
  echo "$token"
}
wait_health() {
  local base=$1
  for _ in $(seq 1 60); do
    curl -sf "$base/actuator/health" >/dev/null 2>&1 && return 0
    sleep 2
  done
  echo "[fail] 应用未启动，见 runs/app-lifecycle.log"; return 1
}

# ---------- A. 超时关单 ----------
echo "== A. 待支付超时关单（pay-timeout-minutes=0）"
java -jar lg-app/target/lg-app-1.0.0.jar --server.port=8091 \
     --linkgather.trade.pay-timeout-minutes=0 > runs/app-lifecycle.log 2>&1 &
APP1=$!
wait_health http://localhost:8091 || { kill $APP1; exit 1; }
BASE=http://localhost:8091
TOKEN=$(token_of $BASE 13800000004) || { kill $APP1 2>/dev/null; exit 1; }
STOCK_BEFORE=$(curl -s "$BASE/api/inventory/activities/6001/stock?skuId=5001" -H "Authorization: Bearer $TOKEN" | jqget 'd["data"]["stock"]')
ORDER_NO=$(curl -s -X POST "$BASE/api/orders" -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"activityId":6001,"quantity":1}' | jqget 'd["data"]["orderNo"]')
echo "下单 $ORDER_NO，下单前库存 $STOCK_BEFORE"
STATUS=0
for _ in $(seq 1 15); do
  # 下单落库是异步的，轮询期间可能短暂查不到订单，按空值继续等
  STATUS=$(curl -s "$BASE/api/orders/$ORDER_NO" -H "Authorization: Bearer $TOKEN" \
    | jqget 'd.get("data",{}).get("status","")' 2>/dev/null)
  [ "$STATUS" = "3" ] && break
  sleep 1
done
STOCK_AFTER=$(curl -s "$BASE/api/inventory/activities/6001/stock?skuId=5001" -H "Authorization: Bearer $TOKEN" | jqget 'd["data"]["stock"]')
echo "订单状态 $STATUS（3=已取消），库存 $STOCK_BEFORE -> $STOCK_AFTER"
if [ "$STATUS" = "3" ] && [ "$STOCK_BEFORE" = "$STOCK_AFTER" ]; then
  echo "[ok] 超时关单并回滚库存"
else
  echo "[fail] 关单/回滚不符合预期"; FAIL=1
fi
docker exec linkgather-mysql mysql -uroot -proot123 -N -e \
  "SELECT CONCAT('流水: ', type, ' ', delta) FROM linkgather.t_stock_log WHERE order_no='$ORDER_NO';" 2>/dev/null
kill $APP1 2>/dev/null; wait $APP1 2>/dev/null

# ---------- B. 超时解散退款 ----------
echo "== B. 拼团超时未成团 → 解散 + 退款 + 回滚库存（活动 6002，2 人成团）"
java -jar lg-app/target/lg-app-1.0.0.jar --server.port=8092 > runs/app-lifecycle.log 2>&1 &
APP2=$!
trap 'kill $APP2 2>/dev/null' EXIT
wait_health http://localhost:8092 || exit 1
BASE=http://localhost:8092
TOKEN=$(token_of $BASE 13800000005) || exit 1
STOCK_BEFORE2=$(curl -s "$BASE/api/inventory/activities/6002/stock?skuId=5002" -H "Authorization: Bearer $TOKEN" | jqget 'd["data"]["stock"]')
ORDER_NO2=$(curl -s -X POST "$BASE/api/orders" -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"activityId":6002,"quantity":1}' | jqget 'd["data"]["orderNo"]')
echo "下单 $ORDER_NO2，下单前库存 $STOCK_BEFORE2"
sleep 2
PAID=$(curl -s -X POST "$BASE/api/orders/$ORDER_NO2/pay" -H "Authorization: Bearer $TOKEN" | jqget 'd["data"]["paid"]')
echo "支付结果 paid=$PAID（1/2 人，无法成团），拼团状态: $(curl -s "$BASE/api/groups/activities/6002" -H "Authorization: Bearer $TOKEN" | jqget 'd["data"]["statusText"]')"
docker exec linkgather-mysql mysql -uroot -proot123 -e \
  "UPDATE linkgather.t_group_instance SET deadline = DATE_SUB(NOW(), INTERVAL 1 MINUTE) WHERE activity_id = 6002;" 2>/dev/null
echo "deadline 已改到 1 分钟前，等待 GroupDissolveJob（每 30s）..."
GROUP=""
for _ in $(seq 1 20); do
  GROUP=$(curl -s "$BASE/api/groups/activities/6002" -H "Authorization: Bearer $TOKEN" \
    | jqget 'd.get("data",{}).get("status","")' 2>/dev/null)
  [ "$GROUP" = "2" ] && break
  sleep 3
done
sleep 2
STATUS2=$(curl -s "$BASE/api/orders/$ORDER_NO2" -H "Authorization: Bearer $TOKEN" | jqget 'd["data"]["status"]')
STOCK_AFTER2=$(curl -s "$BASE/api/inventory/activities/6002/stock?skuId=5002" -H "Authorization: Bearer $TOKEN" | jqget 'd["data"]["stock"]')
echo "拼团状态 $GROUP（2=已解散），订单状态 $STATUS2（4=已退款），库存 $STOCK_BEFORE2 -> $STOCK_AFTER2"
if [ "$GROUP" = "2" ] && [ "$STATUS2" = "4" ] && [ "$STOCK_BEFORE2" = "$STOCK_AFTER2" ]; then
  echo "[ok] 解散 + 退款 + 回滚库存"
else
  echo "[fail] 解散链路不符合预期"; FAIL=1
fi
docker exec linkgather-mysql mysql -uroot -proot123 -N -e \
  "SELECT CONCAT('流水: ', type, ' ', delta) FROM linkgather.t_stock_log WHERE order_no='$ORDER_NO2';" 2>/dev/null
echo "== 生命周期演示结束"
exit "$FAIL"
