#!/usr/bin/env bash
# 完整测试：编译/单测/集成测试 + 六个业务冒烟 + 异常链路 + WebSocket + 压测 + 前端 E2E
set -uo pipefail
cd "$(dirname "$0")/.."

LOGDIR=runs/full-test
mkdir -p "$LOGDIR"
RESULTS=()
FAILED=0
TOTAL=0

note()  { printf '\n\033[1m===== %s =====\033[0m\n' "$*"; }
jqget() { python3 -c "import sys,json;d=json.load(sys.stdin);print($1)" 2>/dev/null; }

mysql_ready() {
  docker exec linkgather-mysql mysqladmin ping -uroot -proot123 --silent >/dev/null 2>&1
}

reset_db() {
  note "重置数据库（schema + seed）"
  docker compose down -v >/dev/null 2>&1
  docker compose up -d >/dev/null 2>&1
  for _ in $(seq 1 60); do mysql_ready && break; sleep 2; done
  mysql_ready || { echo "[fatal] MySQL 未就绪"; return 1; }
  # entrypoint 初始化阶段会临时起一个 mysqld，ping 通了不代表最终实例就绪
  sleep 6
  for _ in $(seq 1 30); do
    docker exec linkgather-mysql mysql -uroot -proot123 -N -e "SELECT COUNT(*) FROM linkgather.t_user" >/dev/null 2>&1 && break
    sleep 2
  done
  docker exec linkgather-mysql mysql -uroot -proot123 -N -e "SELECT COUNT(*) FROM linkgather.t_user" >/dev/null 2>&1
}

stop_app() { pkill -f "lg-app/target/lg-app-1.0.0.jar" 2>/dev/null; sleep 1; }

start_app() {
  stop_app
  java -jar lg-app/target/lg-app-1.0.0.jar > "$LOGDIR/app.log" 2>&1 &
  APP_PID=$!
  for _ in $(seq 1 60); do curl -sf localhost:8090/actuator/health >/dev/null 2>&1 && return 0; sleep 2; done
  echo "[fatal] 应用未启动，见 $LOGDIR/app.log"; return 1
}

run_step() {
  local name=$1; shift
  if [ -n "${ONLY:-}" ] && ! printf '%s' "$name" | grep -qE "$ONLY"; then
    echo "  [skip] $name"
    return 0
  fi
  TOTAL=$((TOTAL + 1))
  note "$name"
  local log="$LOGDIR/$(echo "$name" | tr ' /' '__').log"
  if "$@" > "$log" 2>&1; then
    echo "  [ok] $name"
    RESULTS+=("ok   $name")
  else
    echo "  [fail] $name（日志：$log）"
    tail -20 "$log" | sed 's/^/    /'
    RESULTS+=("fail $name")
    FAILED=$((FAILED + 1))
  fi
}

step_script() {
  local script=$1
  reset_db || return 1
  stop_app
  bash "scripts/$script"
}

step_verify() {
  ./../.tools/mvn.sh verify
}

step_ws() {
  reset_db || return 1
  start_app || return 1
  node scripts/ws-smoke.mjs
  local rc=$?
  stop_app
  return $rc
}

step_e2e() {
  reset_db || return 1
  start_app || return 1
  local logdir_abs; logdir_abs="$(pwd)/$LOGDIR"
  ( cd frontend && node node_modules/vite/bin/vite.js --port 5173 --host 127.0.0.1 > "$logdir_abs/vite.log" 2>&1 ) &
  local vite_pid=$!
  for _ in $(seq 1 40); do curl -sf localhost:5173 >/dev/null 2>&1 && break; sleep 1; done
  node frontend/scripts/e2e.mjs
  local rc=$?
  kill "$vite_pid" 2>/dev/null
  stop_app
  return $rc
}

step_loadtest() {
  reset_db || return 1
  stop_app
  bash scripts/loadtest.sh
}

main() {
  date
  echo "工作目录：$(pwd)"
  echo "提交：$(git rev-parse --short HEAD)"

  run_step "编译 + 单测 + 集成测试（mvn verify）" step_verify

  run_step "主链路冒烟"            step_script smoke.sh
  run_step "管理端冒烟"            step_script admin-smoke.sh
  run_step "逆向链路冒烟"          step_script reverse-smoke.sh
  run_step "购物车冒烟"            step_script cart-smoke.sh
  run_step "广度冒烟"              step_script breadth-smoke.sh
  run_step "社区/营销/账号冒烟"    step_script community-smoke.sh
  run_step "异常链路演示"          step_script demo-lifecycle.sh
  run_step "WebSocket 来单提醒"    step_ws
  run_step "并发压测"              step_loadtest
  run_step "前端 E2E（22 张截图）" step_e2e

  printf '\n\033[1m===== 汇总 =====\033[0m\n'
  printf '%s\n' "${RESULTS[@]}"
  echo "通过 $((TOTAL - FAILED))/$TOTAL"
  [ "$FAILED" -eq 0 ]
}

main "$@"
