#!/usr/bin/env bash
# 点评社区 + 营销 + 账号 冒烟
set -uo pipefail
cd "$(dirname "$0")/.."
BASE=${BASE:-http://localhost:8090}
mkdir -p runs
if ! curl -sf "$BASE/actuator/health" >/dev/null 2>&1; then
  echo "[boot] 启动应用..."
  java -jar lg-app/target/lg-app-1.0.0.jar > runs/app.log 2>&1 &
  APP_PID=$!
  trap 'kill $APP_PID 2>/dev/null; wait $APP_PID 2>/dev/null' EXIT
  for _ in $(seq 1 60); do curl -sf "$BASE/actuator/health" >/dev/null 2>&1 && break; sleep 2; done
fi
jqget() { python3 -c "import sys,json;d=json.load(sys.stdin);print($1)"; }
FAIL=0
check() { if [ "$2" = "$3" ]; then echo "  [ok] $1"; else echo "  [FAIL] $1: $2 != $3"; FAIL=$((FAIL+1)); fi; }
check_ge() { if [ "$2" -ge "$3" ] 2>/dev/null; then echo "  [ok] $1"; else echo "  [FAIL] $1: $2 < $3"; FAIL=$((FAIL+1)); fi; }

token_of() {
  local phone=$1
  for attempt in 0 1; do
    local code
    code=$(curl -s -X POST "$BASE/api/auth/sms-code?phone=$phone" | jqget 'd.get("data",{}).get("devCode","")' 2>/dev/null)
    if [ -n "$code" ]; then
      curl -s -X POST "$BASE/api/auth/login" -H 'Content-Type: application/json' \
        -d "{\"phone\":\"$phone\",\"code\":\"$code\"}" | jqget 'd["data"]["accessToken"]'
      return
    fi
    [ "$attempt" = "0" ] && { echo "  [warn] 频控，等待 61s"; sleep 61; }
  done
}

echo "== A. 账号：微信 mock 登录 + 资料 + 地址簿"
WX=$(curl -s -X POST "$BASE/api/auth/wechat" -H 'Content-Type: application/json' -d '{"code":"demo-openid-001"}')
WT=$(echo "$WX" | jqget 'd["data"]["accessToken"]' 2>/dev/null)
[ -n "$WT" ] && echo "  [ok] 微信登录" || { echo "  [FAIL] 微信登录"; FAIL=$((FAIL+1)); }
curl -s -X PUT "$BASE/api/users/me" -H "Authorization: Bearer $WT" -H 'Content-Type: application/json' \
  -d '{"nickname":"微信小邻","bio":"爱拼团"}' >/dev/null
BIO=$(curl -s "$BASE/api/users/me" -H "Authorization: Bearer $WT" | jqget 'd["data"]["bio"]')
check "修改资料" "$BIO" "爱拼团"
curl -s -X POST "$BASE/api/addresses" -H "Authorization: Bearer $WT" -H 'Content-Type: application/json' \
  -d '{"receiver":"小邻","phone":"13800000009","city":"北京","district":"朝阳","detail":"望京西路 1 号","isDefault":true}' >/dev/null
ADDR=$(curl -s "$BASE/api/addresses" -H "Authorization: Bearer $WT")
check "地址数量" "$(echo "$ADDR" | jqget 'len(d["data"])')" "1"
check "默认地址" "$(echo "$ADDR" | jqget 'd["data"][0]["isDefault"]')" "True"

echo "== B. 点评社区：关注流 / 详情 / 点赞 / 收藏 / 评论 / 发布"
LEADER=$(token_of 13800000001)
check_ge "关注流条数" "$(curl -s "$BASE/api/notes/feed?size=10" -H "Authorization: Bearer $LEADER" | jqget 'len(d["data"])')" "1"
DETAIL=$(curl -s "$BASE/api/notes/8101" -H "Authorization: Bearer $LEADER")
check "笔记标题" "$(echo "$DETAIL" | jqget 'd["data"]["title"]')" "望京这家自提点的蓝莓真的绝"
LIKE=$(curl -s -X POST "$BASE/api/notes/8101/like" -H "Authorization: Bearer $LEADER")
check "点赞" "$(echo "$LIKE" | jqget 'd["data"]["active"]')" "True"
FAV=$(curl -s -X POST "$BASE/api/notes/8101/favorite" -H "Authorization: Bearer $LEADER")
check "收藏" "$(echo "$FAV" | jqget 'd["data"]["active"]')" "True"
curl -s -X POST "$BASE/api/notes/8101/comments" -H "Authorization: Bearer $LEADER" \
  -H 'Content-Type: application/json' -d '{"content":"已下单，等自提"}' >/dev/null
check_ge "评论数" "$(curl -s "$BASE/api/notes/8101/comments" -H "Authorization: Bearer $LEADER" | jqget 'len(d["data"])')" "2"
NOTE=$(curl -s -X POST "$BASE/api/notes" -H "Authorization: Bearer $LEADER" -H 'Content-Type: application/json' \
  -d '{"title":"周末拼团小结","content":"这周开了两团，蓝莓和苹果都成团了，自提点体验不错。","images":[]}')
NOTE_ID=$(echo "$NOTE" | jqget 'd["data"]["id"]')
[ -n "$NOTE_ID" ] && echo "  [ok] 发布笔记" || echo "  [FAIL] 发布笔记"
PROFILE=$(curl -s "$BASE/api/users/1001/profile" -H "Authorization: Bearer $LEADER")
check "粉丝数" "$(echo "$PROFILE" | jqget 'd["data"]["followerCount"]')" "1"
UNFOLLOW=$(curl -s -X POST "$BASE/api/users/1002/follow" -H "Authorization: Bearer $LEADER")
check "取关" "$(echo "$UNFOLLOW" | jqget 'd["data"]["active"]')" "False"
curl -s -X POST "$BASE/api/users/1002/follow" -H "Authorization: Bearer $LEADER" >/dev/null

echo "== C. 营销：领券 / 下单抵扣 / 关单退券"
check_ge "店铺券数量" "$(curl -s "$BASE/api/coupons?shopId=3001" -H "Authorization: Bearer $LEADER" | jqget 'len(d["data"])')" "1"
curl -s -X POST "$BASE/api/coupons/7101/claim" -H "Authorization: Bearer $LEADER" >/dev/null
check "我的券" "$(curl -s "$BASE/api/coupons/mine" -H "Authorization: Bearer $LEADER" | jqget 'len(d["data"])')" "1"
check "可用券" "$(curl -s "$BASE/api/coupons/available?shopId=3001&amount=39.80" -H "Authorization: Bearer $LEADER" | jqget 'len(d["data"])')" "1"
ORDER=$(curl -s -X POST "$BASE/api/orders" -H "Authorization: Bearer $LEADER" -H 'Content-Type: application/json' \
  -d '{"activityId":6001,"quantity":2,"couponId":7101}')
ORDER_NO=$(echo "$ORDER" | jqget 'd["data"]["orderNo"]')
sleep 2
D=$(curl -s "$BASE/api/orders/$ORDER_NO" -H "Authorization: Bearer $LEADER")
check "实付金额" "$(echo "$D" | jqget 'format(float(d["data"]["amount"]),".2f")')" "34.80"
check "优惠金额" "$(echo "$D" | jqget 'format(float(d["data"]["discountAmount"]),".2f")')" "5.00"
check "券已使用" "$(curl -s "$BASE/api/coupons/mine?status=1" -H "Authorization: Bearer $LEADER" | jqget 'len(d["data"])')" "1"
curl -s -X POST "$BASE/api/orders/$ORDER_NO/cancel" -H "Authorization: Bearer $LEADER" >/dev/null
check "取消后退券" "$(curl -s "$BASE/api/coupons/mine?status=0" -H "Authorization: Bearer $LEADER" | jqget 'len(d["data"])')" "1"

echo "== D. 权限：普通用户不能建平台券"
CODE=$(curl -s -X POST "$BASE/api/coupons" -H "Authorization: Bearer $LEADER" -H 'Content-Type: application/json' \
  -d '{"title":"越权券","type":1,"threshold":10,"amount":1,"total":10,"beginTime":"2026-01-01 00:00:00","endTime":"2026-12-31 00:00:00"}' | jqget 'd["code"]')
check "普通用户建平台券被拒" "$CODE" "2002"

[ "$FAIL" -eq 0 ] && { echo "[ok] 社区/营销/账号冒烟全部通过"; exit 0; } || { echo "[FAIL] $FAIL 项失败"; exit 1; }
