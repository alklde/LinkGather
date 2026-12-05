#!/usr/bin/env bash
# 管理端冒烟：权限隔离 → 团长审批 → 活动巡检/下架 → 订单查询/导出 → 经营看板
#            → 核销记录 → 账单打款确认
# 前置：docker compose up -d（全新库）&& mvn package
set -uo pipefail
cd "$(dirname "$0")/.."

BASE=${BASE:-http://localhost:8090}
LOG=runs/app-admin.log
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
check_ge() { if python3 -c "import sys;sys.exit(0 if float('$2') >= float('$3') else 1)"; then echo "[ok] $1（$2 >= $3）"; else echo "[fail] $1：$2 < $3"; FAIL=1; fi; }

# 同一手机号 60 秒内只能发一次验证码：被频控时等待重试，保证脚本可连续回归
token_of() {
  local phone=$1 code attempt
  for attempt in 0 1 2; do
    code=$(curl -s -X POST "$BASE/api/auth/sms-code?phone=$phone" | jqget 'd.get("data",{}).get("devCode","")' 2>/dev/null || echo "")
    [ -n "$code" ] && break
    echo "  [warn] $phone 验证码被频控，等待 61s 重试" >&2
    sleep 61
  done
  [ -z "$code" ] && return 1
  curl -s -X POST "$BASE/api/auth/login" -H 'Content-Type: application/json' \
    -d "{\"phone\":\"$phone\",\"code\":\"$code\"}" | jqget 'd.get("data",{}).get("accessToken","")' 2>/dev/null
}

echo "== 1. 权限隔离：普通用户访问管理端应 403"
ADMIN=$(token_of 13900000000)
USER=$(token_of 13800000002)
[ -z "$ADMIN" ] && { echo "[fail] 管理员登录失败"; exit 1; }
[ -z "$USER" ] && { echo "[fail] 普通用户登录失败"; exit 1; }
HTTP=$(curl -s -o /dev/null -w '%{http_code}' "$BASE/api/admin/orders" -H "Authorization: Bearer $USER")
CODE=$(curl -s "$BASE/api/admin/orders" -H "Authorization: Bearer $USER" | jqget 'd["code"]')
check "非管理员访问管理端 HTTP 状态" "$HTTP" "403"
check "非管理员错误码 2002" "$CODE" "2002"

echo "== 2. 团长审批：用户提交申请 → 管理员调整分佣比例通过"
LEADER_ID=$(curl -s -X POST "$BASE/api/leaders/apply" -H "Authorization: Bearer $USER" \
  -H 'Content-Type: application/json' -d '{"realName":"林小满","phone":"13800000002"}' | jqget 'd["data"]["id"]')
echo "leaderId=$LEADER_ID"
APPROVED=$(curl -s -X POST "$BASE/api/admin/leaders/$LEADER_ID/approve?commissionRate=0.08" \
  -H "Authorization: Bearer $ADMIN")
check "审批后状态（1=通过）" "$(echo "$APPROVED" | jqget 'd["data"]["status"]')" "1"
RATE=$(echo "$APPROVED" | jqget 'd["data"]["commissionRate"]')
check "审批时调整分佣比例" "$(python3 -c "print(float('$RATE') == 0.08)")" "True"
PENDING=$(curl -s "$BASE/api/admin/leaders?status=0" -H "Authorization: Bearer $ADMIN" | jqget 'd["data"]["total"]')
echo "待审核团长数：$PENDING"

echo "== 3. 活动巡检与强制下架"
SHOP=$(curl -s -X POST "$BASE/api/shops" -H "Authorization: Bearer $USER" \
  -H 'Content-Type: application/json' \
  -d '{"name":"林小满社区店","address":"北京市朝阳区望京东路 1 号","longitude":116.49,"latitude":39.99}' \
  | jqget 'd["data"]["id"]')
PRODUCT_RESP=$(curl -s -X POST "$BASE/api/products" -H "Authorization: Bearer $USER" \
  -H 'Content-Type: application/json' \
  -d "{\"shopId\":$SHOP,\"name\":\"管理端演示苹果\",\"category\":\"fruit\",\"description\":\"管理端演示商品\",\"skus\":[{\"name\":\"3 斤装\",\"price\":12.90}]}")
PRODUCT_ID=$(echo "$PRODUCT_RESP" | jqget 'd["data"]["id"]')
SKU_ID=$(echo "$PRODUCT_RESP" | jqget 'd["data"]["skus"][0]["id"]')
START=$(date '+%Y-%m-%d %H:%M:%S')
END=$(date -d '+2 days' '+%Y-%m-%d %H:%M:%S')
ACT_RESP=$(curl -s -X POST "$BASE/api/activities" -H "Authorization: Bearer $USER" \
  -H 'Content-Type: application/json' \
  -d "{\"shopId\":$SHOP,\"productId\":$PRODUCT_ID,\"skuId\":$SKU_ID,\"title\":\"管理端演示拼团\",\"groupPrice\":9.90,\"originPrice\":12.90,\"targetMembers\":2,\"totalStock\":20,\"startTime\":\"$START\",\"endTime\":\"$END\"}")
ACT_ID=$(echo "$ACT_RESP" | jqget 'd["data"]["activity"]["id"]')
echo "shopId=$SHOP productId=$PRODUCT_ID activityId=$ACT_ID"
ADMIN_ACT_TOTAL=$(curl -s "$BASE/api/admin/activities?shopId=$SHOP" -H "Authorization: Bearer $ADMIN" | jqget 'd["data"]["total"]')
check_ge "管理端按店铺查询活动" "$ADMIN_ACT_TOTAL" "1"
curl -s -X POST "$BASE/api/admin/activities/$ACT_ID/stop" -H "Authorization: Bearer $ADMIN" >/dev/null
ACT_STATUS=$(curl -s "$BASE/api/activities/$ACT_ID" | jqget 'd["data"]["activity"]["status"]')
check "强制下架后活动状态（3=已停止）" "$ACT_STATUS" "3"

echo "== 4. 订单查询、详情与 CSV 导出"
ORDER_NO=$(curl -s -X POST "$BASE/api/orders" -H "Authorization: Bearer $USER" \
  -H 'Content-Type: application/json' -d '{"activityId":6001,"quantity":1}' | jqget 'd["data"]["orderNo"]')
sleep 2
PAID=$(curl -s -X POST "$BASE/api/orders/$ORDER_NO/pay" -H "Authorization: Bearer $USER" | jqget 'd["data"]["paid"]')
check "支付结果" "$PAID" "True"
ADMIN_ORDER=$(curl -s "$BASE/api/admin/orders/$ORDER_NO" -H "Authorization: Bearer $ADMIN")
check "管理端订单详情订单号" "$(echo "$ADMIN_ORDER" | jqget 'd["data"]["orderNo"]')" "$ORDER_NO"
LIST_TOTAL=$(curl -s "$BASE/api/admin/orders?orderNo=$ORDER_NO" -H "Authorization: Bearer $ADMIN" | jqget 'd["data"]["total"]')
check "管理端按订单号查询" "$LIST_TOTAL" "1"
curl -s "$BASE/api/admin/orders/export.csv" -H "Authorization: Bearer $ADMIN" > runs/orders.csv
grep -q "订单号,批次号,用户ID" runs/orders.csv && grep -q "$ORDER_NO" runs/orders.csv \
  && echo "[ok] CSV 导出包含表头与订单" || { echo "[fail] CSV 导出内容不符合预期"; FAIL=1; }

echo "== 5. 核销记录"
VERIFY_CODE=$(curl -s "$BASE/api/orders/$ORDER_NO" -H "Authorization: Bearer $USER" | jqget 'd["data"]["verifyCode"]')
curl -s -X POST "$BASE/api/verify" -H "Authorization: Bearer $USER" \
  -H 'Content-Type: application/json' -d "{\"code\":\"$VERIFY_CODE\"}" >/dev/null
VR_TOTAL=$(curl -s "$BASE/api/admin/verify-records" -H "Authorization: Bearer $ADMIN" | jqget 'd["data"]["total"]')
check_ge "管理端核销记录数" "$VR_TOTAL" "1"

echo "== 6. 账单打款确认"
PERIOD=$(date +%Y-%m)
BILL_NO=$(curl -s -X POST "$BASE/api/settlement/bills?period=$PERIOD" -H "Authorization: Bearer $USER" | jqget 'd["data"]["bill"]["billNo"]')
echo "billNo=$BILL_NO"
SETTLED=$(curl -s -X POST "$BASE/api/admin/settlement/bills/$BILL_NO/settle" -H "Authorization: Bearer $ADMIN")
check "管理端打款后账单状态（1=已结算）" "$(echo "$SETTLED" | jqget 'd["data"]["status"]')" "1"
AGAIN=$(curl -s -X POST "$BASE/api/admin/settlement/bills/$BILL_NO/settle" -H "Authorization: Bearer $ADMIN" | jqget 'd["data"]["status"]')
check "重复打款幂等" "$AGAIN" "1"

echo "== 7. 经营看板"
OVERVIEW=$(curl -s "$BASE/api/admin/stats/overview" -H "Authorization: Bearer $ADMIN")
echo "$OVERVIEW"
TOTAL_ORDERS=$(echo "$OVERVIEW" | jqget 'd["data"]["totalOrders"]')
RUNNING=$(echo "$OVERVIEW" | jqget 'd["data"]["runningActivities"]')
PAID_AMOUNT=$(echo "$OVERVIEW" | jqget 'd["data"]["paidAmount"]')
STATUS_LEN=$(echo "$OVERVIEW" | jqget 'len(d["data"]["statusCounts"])')
check_ge "看板订单总数" "$TOTAL_ORDERS" "1"
check_ge "看板进行中活动数" "$RUNNING" "1"
check_ge "看板成交金额" "$PAID_AMOUNT" "1"
check_ge "订单状态分布条数" "$STATUS_LEN" "1"

echo "== 管理端冒烟结束"
[ "$FAIL" = "0" ] && echo "[ok] 全部管理端用例通过" || echo "[fail] 存在失败用例"
exit "$FAIL"
