#!/usr/bin/env bash
# 逆向交易链路冒烟：
#   A. 用户取消未支付订单 → 关单 + 回滚库存（重复取消被拒绝）
#   B. 已支付订单申请退款 → 管理员审核通过 → 订单已退款 + 库存回滚（重复审核被拒绝）
#   C. 退款申请被驳回 → 订单保持已支付
#   D. 已核销订单不允许退款（订单状态机保护）
set -uo pipefail
cd "$(dirname "$0")/.."

BASE=${BASE:-http://localhost:8090}
LOG=runs/app-reverse.log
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

token_of() {
  local phone=$1 code attempt
  for attempt in 0 1; do
    code=$(curl -s -X POST "$BASE/api/auth/sms-code?phone=$phone" | jqget 'd.get("data",{}).get("devCode","")' 2>/dev/null)
    [ -n "$code" ] && break
    [ "$attempt" = "0" ] && { echo "  [warn] $phone 验证码被频控，等待 61s 重试" >&2; sleep 61; }
  done
  if [ -z "$code" ]; then echo "[fail] 无法获取验证码：$phone" >&2; return 1; fi
  curl -s -X POST "$BASE/api/auth/login" -H 'Content-Type: application/json' \
    -d "{\"phone\":\"$phone\",\"code\":\"$code\"}" | jqget 'd.get("data",{}).get("accessToken","")' 2>/dev/null
}

stock_of() {
  curl -s "$BASE/api/inventory/activities/$1/stock?skuId=$2" -H "Authorization: Bearer $TOKEN" \
    | jqget 'd["data"]["stock"]'
}
place_order() {
  curl -s -X POST "$BASE/api/orders" -H "Authorization: Bearer $TOKEN" \
    -H 'Content-Type: application/json' -d "{\"activityId\":$1,\"quantity\":1}" | jqget 'd["data"]["orderNo"]'
}

ADMIN=$(token_of 13900000000)
USER=$(token_of 13800000006)
LEADER=$(token_of 13800000001)

# 每次新建一个活动：拼团实例与库存都与种子数据隔离，脚本可重复执行，
# 也不会因为种子拼团被前面脚本填满而误报「拼团已满员」。
START=$(date '+%Y-%m-%d %H:%M:%S')
END=$(date -d '+2 days' '+%Y-%m-%d %H:%M:%S')
ACT=$(curl -s -X POST "$BASE/api/activities" -H "Authorization: Bearer $LEADER" \
  -H 'Content-Type: application/json' \
  -d "{\"shopId\":3001,\"productId\":4001,\"skuId\":5001,\"title\":\"逆向链路冒烟团\",\"groupPrice\":9.90,\"originPrice\":12.90,\"targetMembers\":5,\"totalStock\":10,\"startTime\":\"$START\",\"endTime\":\"$END\"}" \
  | jqget 'd["data"]["activity"]["id"]')
if [ -z "$ACT" ]; then echo "[fail] 活动创建失败，无法继续" >&2; exit 1; fi
echo "冒烟活动 activityId=$ACT"

echo "== A. 取消未支付订单"
TOKEN=$USER
STOCK0=$(stock_of $ACT 5001)
ORDER_A=$(place_order $ACT)
sleep 2
CANCELLED=$(curl -s -X POST "$BASE/api/orders/$ORDER_A/cancel" -H "Authorization: Bearer $TOKEN" | jqget 'd["data"]["status"]')
check "取消后订单状态（3=已取消）" "$CANCELLED" "3"
STOCK1=$(stock_of $ACT 5001)
check "取消后库存回到下单前" "$STOCK1" "$STOCK0"
AGAIN=$(curl -s -X POST "$BASE/api/orders/$ORDER_A/cancel" -H "Authorization: Bearer $TOKEN" | jqget 'd["code"]')
check "重复取消返回 5002" "$AGAIN" "5002"
LOG_ROWS=$(docker exec linkgather-mysql mysql -uroot -proot123 -N -e \
  "SELECT COUNT(*) FROM linkgather.t_stock_log WHERE order_no='$ORDER_A';" 2>/dev/null)
check "流水条数（DEDUCT + ROLLBACK）" "$LOG_ROWS" "2"

echo "== B. 申请退款 → 管理员审核通过"
ORDER_B=$(place_order $ACT)
sleep 2
TOKEN=$USER
PAID=$(curl -s -X POST "$BASE/api/orders/$ORDER_B/pay" -H "Authorization: Bearer $USER" | jqget 'd["data"]["paid"]')
check "支付结果" "$PAID" "True"
REFUND_B=$(curl -s -X POST "$BASE/api/orders/$ORDER_B/refund" -H "Authorization: Bearer $USER" \
  -H 'Content-Type: application/json' -d '{"reason":"临时有事，不想要了"}' | jqget 'd["data"]["refundNo"]')
echo "refundNo=$REFUND_B"
PENDING=$(curl -s "$BASE/api/admin/refunds?status=0" -H "Authorization: Bearer $ADMIN" | jqget 'd["data"]["total"]')
[ "$PENDING" -ge 1 ] && echo "[ok] 管理员待审核列表包含退款单" || { echo "[fail] 待审核列表为空"; FAIL=1; }
APPROVED=$(curl -s -X POST "$BASE/api/admin/refunds/$REFUND_B/approve" -H "Authorization: Bearer $ADMIN" | jqget 'd["data"]["status"]')
check "审核通过退款单状态（1=已退款）" "$APPROVED" "1"
ORDER_STATUS=$(curl -s "$BASE/api/orders/$ORDER_B" -H "Authorization: Bearer $USER" | jqget 'd["data"]["status"]')
check "订单状态（4=已退款）" "$ORDER_STATUS" "4"
STOCK_AFTER_B=$(stock_of $ACT 5001)
check "退款后库存回到下单前" "$STOCK_AFTER_B" "$STOCK0"
REPEAT=$(curl -s -X POST "$BASE/api/admin/refunds/$REFUND_B/approve" -H "Authorization: Bearer $ADMIN" | jqget 'd["code"]')
check "重复审核返回 5002" "$REPEAT" "5002"

echo "== C. 退款被驳回"
ORDER_C=$(place_order $ACT)
sleep 2
curl -s -X POST "$BASE/api/orders/$ORDER_C/pay" -H "Authorization: Bearer $USER" >/dev/null
REFUND_C=$(curl -s -X POST "$BASE/api/orders/$ORDER_C/refund" -H "Authorization: Bearer $USER" \
  -H 'Content-Type: application/json' -d '{"reason":"买错了"}' | jqget 'd["data"]["refundNo"]')
REJECTED=$(curl -s -X POST "$BASE/api/admin/refunds/$REFUND_C/reject" -H "Authorization: Bearer $ADMIN" | jqget 'd["data"]["status"]')
check "驳回后退款单状态（2=已驳回）" "$REJECTED" "2"
ORDER_C_STATUS=$(curl -s "$BASE/api/orders/$ORDER_C" -H "Authorization: Bearer $USER" | jqget 'd["data"]["status"]')
check "驳回后订单保持已支付" "$ORDER_C_STATUS" "1"
MINE=$(curl -s "$BASE/api/refunds" -H "Authorization: Bearer $USER" | jqget 'd["data"]["total"]')
[ "$MINE" -ge 2 ] && echo "[ok] 我的退款单列表（$MINE 条）" || { echo "[fail] 退款单列表异常"; FAIL=1; }

echo "== D. 已核销订单不允许退款"
TOKEN=$LEADER
ORDER_D=$(place_order $ACT)
sleep 2
curl -s -X POST "$BASE/api/orders/$ORDER_D/pay" -H "Authorization: Bearer $LEADER" >/dev/null
VERIFY_CODE=$(curl -s "$BASE/api/orders/$ORDER_D" -H "Authorization: Bearer $LEADER" | jqget 'd["data"]["verifyCode"]')
curl -s -X POST "$BASE/api/verify" -H "Authorization: Bearer $LEADER" \
  -H 'Content-Type: application/json' -d "{\"code\":\"$VERIFY_CODE\"}" >/dev/null
VERIFIED_STATUS=$(curl -s "$BASE/api/orders/$ORDER_D" -H "Authorization: Bearer $LEADER" | jqget 'd["data"]["status"]')
check "核销后订单状态（2=已核销）" "$VERIFIED_STATUS" "2"
REFUSE=$(curl -s -X POST "$BASE/api/orders/$ORDER_D/refund" -H "Authorization: Bearer $LEADER" \
  -H 'Content-Type: application/json' -d '{"reason":"试图给已核销订单退款"}' | jqget 'd["code"]')
check "已核销订单退款返回 5004" "$REFUSE" "5004"

echo "== E. 普通用户不能审核退款"
HTTP=$(curl -s -o /dev/null -w '%{http_code}' -X POST "$BASE/api/admin/refunds/$REFUND_C/approve" \
  -H "Authorization: Bearer $USER")
check "普通用户审核退款 HTTP 403" "$HTTP" "403"

echo "== 逆向链路冒烟结束"
[ "$FAIL" = "0" ] && echo "[ok] 全部逆向链路用例通过" || echo "[fail] 存在失败用例"
exit "$FAIL"
