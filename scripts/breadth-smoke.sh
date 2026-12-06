#!/usr/bin/env bash
# 广度冒烟：分类/商品/图片上传/营业状态/员工/自提点/评价/统计/Excel
set -uo pipefail
cd "$(dirname "$0")/.."
BASE=${BASE:-http://localhost:8090}
LOG=runs/app.log
mkdir -p runs
FAIL=0

if ! curl -sf "$BASE/actuator/health" >/dev/null 2>&1; then
  echo "[boot] 启动应用..."
  java -jar lg-app/target/lg-app-1.0.0.jar > "$LOG" 2>&1 &
  APP_PID=$!
  trap 'kill $APP_PID 2>/dev/null; wait $APP_PID 2>/dev/null' EXIT
  for _ in $(seq 1 60); do curl -sf "$BASE/actuator/health" >/dev/null 2>&1 && break; sleep 2; done
fi

jqget() { python3 -c "import sys,json;d=json.load(sys.stdin);print($1)" 2>/dev/null; }
check() { if [ "$2" = "$3" ]; then echo "  [ok] $1"; else echo "  [FAIL] $1: 期望 $3，实际 $2"; FAIL=$((FAIL+1)); fi; }
login() {
  local phone=$1 code token
  for attempt in 0 1; do
    code=$(curl -s -X POST "$BASE/api/auth/sms-code?phone=$phone" | jqget 'd.get("data",{}).get("devCode","")')
    [ -n "$code" ] && break
    [ "$attempt" = "0" ] && { echo "  [warn] $phone 频控，等待 61s" >&2; sleep 61; }
  done
  token=$(curl -s -X POST "$BASE/api/auth/login" -H 'Content-Type: application/json' -d "{\"phone\":\"$phone\",\"code\":\"$code\"}" | jqget 'd.get("data",{}).get("accessToken","")')
  echo "$token"
}

LEADER=$(login 13800000001)
ADMIN=$(login 13900000000)
[ -z "$LEADER" ] && { echo "[fail] 团长登录失败"; exit 1; }
[ -z "$ADMIN" ] && { echo "[fail] 管理员登录失败"; exit 1; }

echo "== A. 分类 CRUD"
CAT=$(curl -s -X POST "$BASE/api/categories" -H "Authorization: Bearer $LEADER" -H 'Content-Type: application/json' -d '{"shopId":3001,"name":"限时特惠","sort":9}')
CAT_ID=$(echo "$CAT" | jqget 'd.get("data",{}).get("id","")')
[ -n "$CAT_ID" ] && echo "  [ok] 新建分类 id=$CAT_ID" || { echo "  [FAIL] 新建分类 $CAT"; FAIL=$((FAIL+1)); }
UPD=$(curl -s -X PUT "$BASE/api/categories/$CAT_ID" -H "Authorization: Bearer $LEADER" -H 'Content-Type: application/json' -d '{"name":"限时秒杀","sort":10}' | jqget 'd["data"]["name"]')
check "修改分类" "$UPD" "限时秒杀"
curl -s -X DELETE "$BASE/api/categories/$CAT_ID" -H "Authorization: Bearer $LEADER" >/dev/null
LEFT=$(curl -s "$BASE/api/categories?shopId=3001" -H "Authorization: Bearer $LEADER" | jqget 'len(d["data"])')
check "禁用后分类数" "$LEFT" "2"

echo "== B. 商品编辑与上下架"
BEFORE=$(curl -s "$BASE/api/products/4001" | jqget 'd["data"]["name"]')
curl -s -X PUT "$BASE/api/products/4001" -H "Authorization: Bearer $LEADER" -H 'Content-Type: application/json' \
  -d "{\"name\":\"$BEFORE\",\"categoryId\":3101,\"description\":\"烟台红富士 5 斤装，脆甜多汁\"}" >/dev/null
DESC=$(curl -s "$BASE/api/products/4001" | jqget 'd["data"]["description"]')
check "商品描述更新" "$DESC" "烟台红富士 5 斤装，脆甜多汁"
curl -s -X POST "$BASE/api/products/4001/status?status=0" -H "Authorization: Bearer $LEADER" >/dev/null
OFF=$(curl -s "$BASE/api/products/4001" | jqget 'd["data"]["status"]')
check "下架商品" "$OFF" "0"
curl -s -X POST "$BASE/api/products/4001/status?status=1" -H "Authorization: Bearer $LEADER" >/dev/null

echo "== C. 图片上传（本地存储）"
python3 - <<'PY'
import zlib, struct
def chunk(t, d):
    c = t + d
    return struct.pack('>I', len(d)) + c + struct.pack('>I', zlib.crc32(c) & 0xffffffff)
png = (b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', 1, 1, 8, 2, 0, 0, 0))
       + chunk(b'IDAT', zlib.compress(b'\x00\xff\x6b\x35')) + chunk(b'IEND', b''))
open('runs/pixel.png','wb').write(png)
PY
UP=$(curl -s -X POST "$BASE/api/files" -H "Authorization: Bearer $LEADER" -F file=@runs/pixel.png)
URL=$(echo "$UP" | jqget 'd.get("data",{}).get("url","")')
[ -n "$URL" ] && echo "  [ok] 上传成功 $URL" || { echo "  [FAIL] 上传 $UP"; FAIL=$((FAIL+1)); }
CODE=$(curl -s -o /dev/null -w '%{http_code}' "$BASE$URL")
check "访问上传图片" "$CODE" "200"

echo "== D. 营业状态"
curl -s -X POST "$BASE/api/shops/3001/business?status=0" -H "Authorization: Bearer $LEADER" >/dev/null
CLOSED=$(curl -s "$BASE/api/shops/3001" | jqget 'd["data"]["businessStatus"]')
check "休息中" "$CLOSED" "0"
curl -s -X POST "$BASE/api/shops/3001/business?status=1" -H "Authorization: Bearer $LEADER" >/dev/null

echo "== E. 员工管理"
STAFF=$(curl -s -X POST "$BASE/api/staff" -H "Authorization: Bearer $LEADER" -H 'Content-Type: application/json' -d '{"shopId":3002,"phone":"13900000000","name":"小赵","role":2}')
STAFF_ID=$(echo "$STAFF" | jqget 'd.get("data",{}).get("id","")')
[ -n "$STAFF_ID" ] && echo "  [ok] 添加核销员 id=$STAFF_ID" || { echo "  [FAIL] 添加员工 $STAFF"; FAIL=$((FAIL+1)); }
STAFF_N=$(curl -s "$BASE/api/staff?shopId=3002" -H "Authorization: Bearer $LEADER" | jqget 'len(d["data"])')
check "员工列表" "$STAFF_N" "1"

echo "== F. 自提点"
PP=$(curl -s -X POST "$BASE/api/pickup-points" -H "Authorization: Bearer $LEADER" -H 'Content-Type: application/json' -d '{"shopId":3001,"name":"望京西门自提柜","address":"望京西园三区 116 号","longitude":116.48,"latitude":39.99}')
PP_ID=$(echo "$PP" | jqget 'd.get("data",{}).get("id","")')
[ -n "$PP_ID" ] && echo "  [ok] 新建自提点 id=$PP_ID" || { echo "  [FAIL] 新建自提点 $PP"; FAIL=$((FAIL+1)); }
PP_N=$(curl -s "$BASE/api/pickup-points?shopId=3001" | jqget 'len(d["data"])')
check "自提点数量" "$PP_N" "2"

echo "== G. 下单→支付→核销→评价"
ORDER=$(curl -s -X POST "$BASE/api/orders" -H "Authorization: Bearer $LEADER" -H 'Content-Type: application/json' -d '{"activityId":6001,"quantity":1}')
ORDER_NO=$(echo "$ORDER" | jqget 'd["data"]["orderNo"]')
sleep 2
curl -s -X POST "$BASE/api/orders/$ORDER_NO/pay" -H "Authorization: Bearer $LEADER" >/dev/null
VCODE=$(curl -s "$BASE/api/orders/$ORDER_NO" -H "Authorization: Bearer $LEADER" | jqget 'd["data"].get("verifyCode","")')
curl -s -X POST "$BASE/api/verify" -H "Authorization: Bearer $LEADER" -H 'Content-Type: application/json' -d "{\"code\":\"$VCODE\"}" >/dev/null
REVIEW=$(curl -s -X POST "$BASE/api/orders/$ORDER_NO/review" -H "Authorization: Bearer $LEADER" -H 'Content-Type: application/json' -d '{"rating":5,"content":"蓝莓很新鲜，自提点也好找","anonymous":false}')
REVIEW_ID=$(echo "$REVIEW" | jqget 'd.get("data",{}).get("id","")')
[ -n "$REVIEW_ID" ] && echo "  [ok] 评价成功 id=$REVIEW_ID" || { echo "  [FAIL] 评价 $REVIEW"; FAIL=$((FAIL+1)); }
DUP=$(curl -s -X POST "$BASE/api/orders/$ORDER_NO/review" -H "Authorization: Bearer $LEADER" -H 'Content-Type: application/json' -d '{"rating":4,"content":"重复评价"}')
check "重复评价被拒" "$(echo "$DUP" | jqget 'd["code"]')" "5012"

echo "== H. 评价汇总与回复"
SUM=$(curl -s "$BASE/api/shops/3001/reviews?page=1&size=3")
COUNT=$(echo "$SUM" | jqget 'd["data"]["count"]')
AVG=$(echo "$SUM" | jqget 'd["data"]["avgRating"]')
check "店铺评价数" "$COUNT" "1"
check "店铺均分" "$(python3 -c "print(f'{float('$AVG'):.1f}')")" "5.0"
curl -s -X POST "$BASE/api/reviews/$REVIEW_ID/reply" -H "Authorization: Bearer $ADMIN" -H 'Content-Type: application/json' -d '{"reply":"谢谢支持，欢迎下次再来"}' >/dev/null
REPLY=$(curl -s "$BASE/api/shops/3001/reviews" | jqget 'd["data"]["page"]["records"][0].get("reply","")')
check "团长回复" "$REPLY" "谢谢支持，欢迎下次再来"

echo "== I. 管理端评价审核"
curl -s -X POST "$BASE/api/admin/reviews/$REVIEW_ID/hide" -H "Authorization: Bearer $ADMIN" >/dev/null
VIS=$(curl -s "$BASE/api/admin/reviews" -H "Authorization: Bearer $ADMIN" | jqget 'd["data"]["records"][0]["status"]')
check "隐藏评价" "$VIS" "0"
curl -s -X POST "$BASE/api/admin/reviews/$REVIEW_ID/show" -H "Authorization: Bearer $ADMIN" >/dev/null

echo "== J. 统计与 Excel 导出"
SALES=$(curl -s "$BASE/api/admin/stats/sales?days=7" -H "Authorization: Bearer $ADMIN" | jqget 'len(d["data"])')
check "7 天趋势" "$SALES" "7"
TOP=$(curl -s "$BASE/api/admin/stats/top-products?limit=5" -H "Authorization: Bearer $ADMIN" | jqget 'len(d["data"])')
[ "$TOP" -ge 1 ] && echo "  [ok] 热销商品 $TOP 个" || { echo "  [FAIL] 热销商品为空"; FAIL=$((FAIL+1)); }
CT=$(curl -s -o runs/orders.xlsx -w '%{content_type}' "$BASE/api/admin/orders/export.xlsx" -H "Authorization: Bearer $ADMIN")
SIZE=$(wc -c < runs/orders.xlsx)
check "Excel Content-Type" "$CT" "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
[ "$SIZE" -gt 3000 ] && echo "  [ok] Excel 大小 $SIZE 字节" || { echo "  [FAIL] Excel 大小 $SIZE"; FAIL=$((FAIL+1)); }

echo
if [ "$FAIL" = "0" ]; then echo "[ok] 广度冒烟全部通过"; else echo "[FAIL] $FAIL 项失败"; exit 1; fi
