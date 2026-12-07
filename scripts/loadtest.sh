#!/usr/bin/env bash
# 压测：多用户并发下单，验证「Redis Lua 扣减 + 流水」在真实 HTTP 并发下不超卖。
# 设计：1000 个用户 × 3 次并发下单 = 3000 个请求，活动库存 2000，期望 2000 成功、1000 售罄，
#       结束后 Redis 库存 = 0，DEDUCT 流水 = 2000，订单落库 = 2000（异步消费者）。
#       可用 USERS / PER_USER / STOCK / CONCURRENCY 覆盖，三个数需满足 USERS*PER_USER > STOCK。
# 前置：docker compose up -d（MySQL 3308 / Redis 6382）、mvn package
set -uo pipefail
cd "$(dirname "$0")/.."

BASE=${BASE:-http://localhost:8090}
CONCURRENCY=${CONCURRENCY:-128}
USERS=${USERS:-1000}
PER_USER=${PER_USER:-3}
STOCK=${STOCK:-2000}
MYSQL_CONTAINER=${MYSQL_CONTAINER:-linkgather-mysql}
LOG=runs/app-loadtest.log
WORK=runs/loadtest
mkdir -p runs "$WORK"
rm -f "$WORK"/*.txt

FAIL=0
check() { # check <描述> <实际> <期望>
  if [ "$2" = "$3" ]; then echo "  [ok] $1 = $2"; else echo "  [fail] $1: 实际=$2 期望=$3"; FAIL=$((FAIL + 1)); fi
}
jqget() { python3 -c "import sys,json;d=json.load(sys.stdin);print($1)" 2>/dev/null; }

# ---------- 0. 应用 ----------
if ! curl -sf "$BASE/actuator/health" >/dev/null 2>&1; then
  echo "[boot] 启动应用（虚拟线程已开启）..."
  java -jar lg-app/target/lg-app-1.0.0.jar > "$LOG" 2>&1 &
  APP_PID=$!
  trap 'kill $APP_PID 2>/dev/null; wait $APP_PID 2>/dev/null' EXIT
  for _ in $(seq 1 60); do
    curl -sf "$BASE/actuator/health" >/dev/null 2>&1 && break
    sleep 2
  done
fi

login() { # login <phone> → 回显 accessToken，频控时等待重试
  local phone=$1 code login token attempt
  for attempt in 0 1; do
    code=$(curl -s -X POST "$BASE/api/auth/sms-code?phone=$phone" | jqget 'd.get("data",{}).get("devCode","")')
    [ -n "$code" ] && break
    [ "$attempt" = "0" ] && { echo "[warn] $phone 被频控，等待 61s" >&2; sleep 61; }
  done
  [ -z "$code" ] && return 1
  login=$(curl -s -X POST "$BASE/api/auth/login" -H 'Content-Type: application/json' \
    -d "{\"phone\":\"$phone\",\"code\":\"$code\"}")
  token=$(echo "$login" | jqget 'd.get("data",{}).get("accessToken","")')
  [ -n "$token" ] && echo "$token"
}

# ---------- 1. 团长开一个「大团」测试活动 ----------
echo "== 1. 团长开团（库存 $STOCK）"
LEADER_TOKEN=$(login 13800000001)
[ -z "$LEADER_TOKEN" ] && { echo "[fail] 团长登录失败"; exit 1; }
START=$(date '+%Y-%m-%d %H:%M:%S')
END=$(date -d '+1 day' '+%Y-%m-%d %H:%M:%S')
ACT=$(curl -s -X POST "$BASE/api/activities" -H "Authorization: Bearer $LEADER_TOKEN" -H 'Content-Type: application/json' \
  -d "{\"shopId\":3001,\"productId\":4001,\"skuId\":5001,\"title\":\"压测活动-$(date +%s)\",\"groupPrice\":9.90,\"originPrice\":39.90,\"targetMembers\":10000,\"totalStock\":$STOCK,\"startTime\":\"$START\",\"endTime\":\"$END\"}")
ACT_ID=$(echo "$ACT" | jqget 'd.get("data",{}).get("activity",{}).get("id","")')
[ -z "$ACT_ID" ] && { echo "[fail] 开团失败: $ACT"; exit 1; }
echo "activityId=$ACT_ID"

# ---------- 2. 批量登录并准备请求 ----------
echo "== 2. 登录 $USERS 个用户，每人 $PER_USER 个并发请求"
REQ="$WORK/requests.txt"
: > "$REQ"
for i in $(seq 1 "$USERS"); do
  TOKEN=$(login "1390000$(printf '%04d' "$i")")
  [ -z "$TOKEN" ] && { echo "[fail] 第 $i 个用户登录失败"; exit 1; }
  for _ in $(seq 1 "$PER_USER"); do echo "$TOKEN" >> "$REQ"; done
done
TOTAL=$(wc -l < "$REQ")
echo "请求数=$TOTAL，并发=$CONCURRENCY"

# ---------- 3. 并发下单 ----------
echo "== 3. 并发下单"
START_MS=$(date +%s%3N)
cat "$REQ" | xargs -P "$CONCURRENCY" -I{} bash -c '
  resp=$(curl -s -X POST "$0/api/orders" -H "Authorization: Bearer $1" -H "Content-Type: application/json" \
    -d "{\"activityId\":$2,\"quantity\":1}")
  printf "%s\n" "$resp" | python3 -c "import sys,json
try: print(json.load(sys.stdin).get(\"code\"))
except Exception: print(-1)" >> "$3"
' "$BASE" {} "$ACT_ID" "$WORK/codes.txt"
END_MS=$(date +%s%3N)
COST=$((END_MS - START_MS))

OK=$(grep -c '^0$' "$WORK/codes.txt" || true)
SOLD_OUT=$(grep -c '^4005$' "$WORK/codes.txt" || true)
OTHER=$(grep -vc -e '^0$' -e '^4005$' "$WORK/codes.txt" || true)
echo "耗时 ${COST}ms，约 $((TOTAL * 1000 / (COST > 0 ? COST : 1))) req/s"

echo "== 4. 不超卖断言"
check "下单成功数" "$OK" "$STOCK"
check "售罄数" "$SOLD_OUT" "$((TOTAL - STOCK))"
check "其他错误数" "$OTHER" "0"

# ---------- 5. Redis 库存 ----------
STOCK_LEFT=$(curl -s "$BASE/api/inventory/activities/$ACT_ID/stock?skuId=5001" -H "Authorization: Bearer $LEADER_TOKEN" | jqget 'd.get("data",{}).get("stock","")')
check "Redis 剩余库存" "$STOCK_LEFT" "0"

# ---------- 6. 异步落库与流水（等待消费者追平） ----------
echo "== 5. 等待异步落库（最多 90s）"
DB_ORDERS=0; DB_LOGS=0
for _ in $(seq 1 90); do
  DB_ORDERS=$(docker exec "$MYSQL_CONTAINER" mysql -uroot -proot123 -N -B linkgather \
    -e "SELECT COUNT(*) FROM t_order WHERE activity_id=$ACT_ID" 2>/dev/null | tr -d '\r')
  DB_LOGS=$(docker exec "$MYSQL_CONTAINER" mysql -uroot -proot123 -N -B linkgather \
    -e "SELECT COUNT(*) FROM t_stock_log WHERE activity_id=$ACT_ID AND type='DEDUCT'" 2>/dev/null | tr -d '\r')
  [ "$DB_ORDERS" = "$STOCK" ] && [ "$DB_LOGS" = "$STOCK" ] && break
  sleep 1
done
check "订单落库数" "$DB_ORDERS" "$STOCK"
check "DEDUCT 流水数" "$DB_LOGS" "$STOCK"

echo
if [ "$FAIL" -eq 0 ]; then
  echo "[done] 压测通过：$TOTAL 个并发请求，库存 $STOCK 精准扣完，无超卖"
else
  echo "[done] 压测失败：$FAIL 项断言未通过"
fi
[ "$FAIL" -eq 0 ]
