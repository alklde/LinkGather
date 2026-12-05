#!/usr/bin/env bash
# 购物车 + 批次结算冒烟：
#   加入购物车 → 累加/改数量 → 勾选合计 → 结算按活动拆单 → 批次支付 → 购物车清空 → 库存扣减
set -uo pipefail
cd "$(dirname "$0")/.."

BASE=${BASE:-http://localhost:8090}
LOG=runs/app-cart.log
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
FAIL=0
check() { if [ "$2" = "$3" ]; then echo "[ok] $1"; else echo "[fail] $1：期望 [$3]，实际 [$2]"; FAIL=1; fi; }
need() { if [ -z "$2" ]; then echo "[fail] $1" >&2; exit 1; fi; }

token_of() {
  local phone=$1 code attempt
  for attempt in 0 1; do
    code=$(curl -s -X POST "$BASE/api/auth/sms-code?phone=$phone" | jqget 'd.get("data",{}).get("devCode","")' 2>/dev/null)
    [ -n "$code" ] && break
    [ "$attempt" = "0" ] && { echo "  [warn] $phone 验证码被频控，等待 61s 重试" >&2; sleep 61; }
  done
  [ -z "$code" ] && { echo "[fail] 无法获取验证码：$phone" >&2; return 1; }
  curl -s -X POST "$BASE/api/auth/login" -H 'Content-Type: application/json' \
    -d "{\"phone\":\"$phone\",\"code\":\"$code\"}" | jqget 'd.get("data",{}).get("accessToken","")' 2>/dev/null
}

LEADER=$(token_of 13800000001)
USER=$(token_of 13800000006)
need "团长登录失败" "$LEADER"
need "用户登录失败" "$USER"

# 每次新建两个活动，避免被其它脚本的拼团状态影响
START=$(date '+%Y-%m-%d %H:%M:%S')
END=$(date -d '+2 days' '+%Y-%m-%d %H:%M:%S')
create_activity() {
  local title=$1 price=$2
  curl -s -X POST "$BASE/api/activities" -H "Authorization: Bearer $LEADER" \
    -H 'Content-Type: application/json' \
    -d "{\"shopId\":3001,\"productId\":4001,\"skuId\":5001,\"title\":\"$title\",\"groupPrice\":$price,\"originPrice\":99.00,\"targetMembers\":5,\"totalStock\":10,\"startTime\":\"$START\",\"endTime\":\"$END\"}" \
    | jqget 'd["data"]["activity"]["id"]'
}
A1=$(create_activity "购物车冒烟团A-9.9" 9.90)
A2=$(create_activity "购物车冒烟团B-29.9" 29.90)
need "活动 A 创建失败" "$A1"
need "活动 B 创建失败" "$A2"
echo "活动 A=$A1, B=$A2"

echo "== 1. 加入购物车"
curl -s -X POST "$BASE/api/cart" -H "Authorization: Bearer $USER" -H 'Content-Type: application/json' \
  -d "{\"activityId\":$A1,\"quantity\":1}" >/dev/null
curl -s -X POST "$BASE/api/cart" -H "Authorization: Bearer $USER" -H 'Content-Type: application/json' \
  -d "{\"activityId\":$A2,\"quantity\":2}" >/dev/null
CART=$(curl -s "$BASE/api/cart" -H "Authorization: Bearer $USER")
COUNT=$(echo "$CART" | jqget 'len(d["data"]["items"])')
TOTAL=$(echo "$CART" | jqget 'format(d["data"]["totalAmount"], ".2f")')
check "购物车条目数" "$COUNT" "2"
check "勾选合计金额（9.90 + 29.90*2）" "$TOTAL" "69.70"

echo "== 2. 重复加入同一活动累加数量"
curl -s -X POST "$BASE/api/cart" -H "Authorization: Bearer $USER" -H 'Content-Type: application/json' \
  -d "{\"activityId\":$A1,\"quantity\":1}" >/dev/null
QTY_A1=$(curl -s "$BASE/api/cart" -H "Authorization: Bearer $USER" | jqget '[i["quantity"] for i in d["data"]["items"] if i["activityId"]=='"$A1"'][0]')
check "重复加入后数量累加为 2" "$QTY_A1" "2"

echo "== 3. 改数量"
ITEM_A2=$(curl -s "$BASE/api/cart" -H "Authorization: Bearer $USER" | jqget '[i["id"] for i in d["data"]["items"] if i["activityId"]=='"$A2"'][0]')
curl -s -X PUT "$BASE/api/cart/$ITEM_A2" -H "Authorization: Bearer $USER" -H 'Content-Type: application/json' \
  -d '{"quantity":1}' >/dev/null
TOTAL2=$(curl -s "$BASE/api/cart" -H "Authorization: Bearer $USER" | jqget 'format(d["data"]["totalAmount"], ".2f")')
check "改数量后合计（9.90*2 + 29.90）" "$TOTAL2" "49.70"

echo "== 4. 结算：按活动拆单"
CHECKOUT=$(curl -s -X POST "$BASE/api/cart/checkout" -H "Authorization: Bearer $USER")
BATCH=$(echo "$CHECKOUT" | jqget 'd.get("data",{}).get("batchNo","")')
ORDER_COUNT=$(echo "$CHECKOUT" | jqget 'len(d.get("data",{}).get("orders",[]))' 2>/dev/null || echo 0)
CHECKOUT_TOTAL=$(echo "$CHECKOUT" | jqget 'format(d["data"]["totalAmount"], ".2f")' 2>/dev/null || echo "")
check "结算生成订单数（按活动拆成 2 单）" "$ORDER_COUNT" "2"
check "结算金额" "$CHECKOUT_TOTAL" "49.70"
need "结算失败：$CHECKOUT" "$BATCH"
echo "batchNo=$BATCH"

echo "== 5. 批次支付"
# 批次支付每次只处理"当时已经落库"的待支付订单，所以循环补支付并回查订单状态，
# 直到批次内两笔订单都是已支付（status=1）。
PAID_COUNT=0
for _ in $(seq 1 10); do
  curl -s -X POST "$BASE/api/orders/batch/$BATCH/pay" -H "Authorization: Bearer $USER" >/dev/null
  PAID_COUNT=$(curl -s "$BASE/api/orders?page=1&size=20" -H "Authorization: Bearer $USER" \
    | jqget 'len([o for o in d["data"]["records"] if o.get("batchNo")=="'"$BATCH"'" and o["status"]==1])')
  [ "$PAID_COUNT" = "2" ] && break
  sleep 1
done
check "批次支付成功订单数" "$PAID_COUNT" "2"

echo "== 6. 购物车已清空"
CART_AFTER=$(curl -s "$BASE/api/cart" -H "Authorization: Bearer $USER" | jqget 'len(d["data"]["items"])')
check "结算后购物车条目数" "$CART_AFTER" "0"

echo "== 7. 库存按活动分别扣减"
STOCK_A1=$(curl -s "$BASE/api/inventory/activities/$A1/stock?skuId=5001" -H "Authorization: Bearer $USER" | jqget 'd["data"]["stock"]')
STOCK_A2=$(curl -s "$BASE/api/inventory/activities/$A2/stock?skuId=5001" -H "Authorization: Bearer $USER" | jqget 'd["data"]["stock"]')
check "活动 A 库存（10-2）" "$STOCK_A1" "8"
check "活动 B 库存（10-1）" "$STOCK_A2" "9"

echo "== 8. 未登录访问购物车"
HTTP=$(curl -s -o /dev/null -w '%{http_code}' "$BASE/api/cart")
check "未登录 HTTP 401" "$HTTP" "401"

echo "== 购物车冒烟结束"
[ "$FAIL" = "0" ] && echo "[ok] 全部购物车用例通过" || echo "[fail] 存在失败用例"
exit "$FAIL"
