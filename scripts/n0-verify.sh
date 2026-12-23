#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd -P)"
state="$root/.dev/n0"
owned_services=0
pids=()
cleanup() {
  for pid in "${pids[@]}"; do
    if kill -0 "$pid" 2>/dev/null; then kill "$pid" 2>/dev/null || true; fi
  done
  for pid in "${pids[@]}"; do wait "$pid" 2>/dev/null || true; done
  if [[ "$owned_services" == 1 ]]; then bash "$root/scripts/n0-services.sh" stop; fi
}
trap cleanup EXIT
trap 'exit 130' INT TERM
if [[ "${1:-}" != "--existing" ]]; then
  [[ ! -e "$state" ]] || { echo "N0 state exists; inspect it or use --existing" >&2; exit 1; }
  owned_services=1
  bash "$root/scripts/n0-services.sh" start
  bash "$root/scripts/n0-seed.sh"
fi
source "$state/env"
export HOME="$root/.dev/cache/home" TMPDIR="$root/.dev/cache/tmp"
export JAVA_TOOL_OPTIONS="-Duser.home=$HOME"
export GYMMASTER_STATIC_LOCATIONS="file:$root/gymMaster/src/main/resources/static/"
export MANAGEMENT_HEALTH_MAIL_ENABLED=false
export GYMMASTER_CORS_ORIGINS=http://127.0.0.1:18081
export GYM_CORS_ORIGINS=http://127.0.0.1:18081
for port in 18080 18087 18081; do
  if lsof -nP -iTCP:"$port" -sTCP:LISTEN >/dev/null 2>&1; then
    echo "Port $port already in use" >&2; exit 1
  fi
done
(cd "$state"; exec env SPRING_MAIN_ALLOW_CIRCULAR_REFERENCES=true SERVER_PORT=18080 SERVER_ADDRESS=127.0.0.1 "$root/.dev/toolchain/jdk/Contents/Home/bin/java" \
  -jar "$root/gym-management-system-master/target/gym.jar") > "$state/admin.log" 2>&1 &
pids+=("$!")
(cd "$state"; exec env SERVER_PORT=18087 SERVER_ADDRESS=127.0.0.1 "$root/.dev/toolchain/jdk/Contents/Home/bin/java" \
  -jar "$root/gymMaster/target/gymMaster-1.0-SNAPSHOT.jar") > "$state/member.log" 2>&1 &
pids+=("$!")
for index in 0 1; do
  port=$((18080 + index * 7))
  ready=0
  for attempt in {1..120}; do
    kill -0 "${pids[$index]}" 2>/dev/null || break
    if curl -fsS --max-time 2 "http://127.0.0.1:$port/$( [[ "$port" == 18080 ]] && echo captchaImage || echo actuator/health )" >/dev/null 2>&1; then ready=1; break; fi
    sleep 1
  done
  [[ "$ready" == 1 ]] || { echo "Service $port failed readiness; inspect SSD logs" >&2; exit 1; }
done
python3 "$root/scripts/n0-http-check.py"
if [[ "${N0_SKIP_BROWSER:-0}" != 1 ]]; then
  (cd "$root/gym-ui"; exec env GYM_DEV_NO_BROWSER=1 GYM_ADMIN_PROXY_TARGET=http://127.0.0.1:18080 \
    VUE_APP_BASE_API=/dev-api VUE_APP_GYMMASTER_API=http://127.0.0.1:18087 \
    bash "$root/scripts/dev-exec.sh" node node_modules/@vue/cli-service/bin/vue-cli-service.js serve --host 127.0.0.1 --port 18081) > "$state/web.log" 2>&1 &
  pids+=("$!")
  ready=0
  for attempt in {1..120}; do
    kill -0 "${pids[2]}" 2>/dev/null || break
    if curl -fsS --max-time 2 http://127.0.0.1:18081/ >/dev/null 2>&1; then ready=1; break; fi
    sleep 1
  done
  [[ "$ready" == 1 ]] || { echo "Web failed readiness; inspect SSD logs" >&2; exit 1; }
  bash "$root/scripts/dev-exec.sh" node "$root/scripts/n0-browser-check.cjs"
fi
python3 "$root/scripts/n0-http-check.py" --stop-owned-admin "${pids[0]}"
