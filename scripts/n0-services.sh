#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd -P)"
state="$root/.dev/n0"
mysql="$root/.dev/toolchain/mysql/bin"
redis="$root/.dev/toolchain/redis/src"
export HOME="$root/.dev/cache/home" TMPDIR="$root/.dev/cache/tmp"
mkdir -p "$HOME" "$TMPDIR"
check_mount() {
  [[ "$root" == /Volumes/*/* ]] || { echo "External volume required" >&2; exit 1; }
  local volume="/Volumes/$(printf '%s' "$root" | cut -d/ -f3)"
  [[ "$(diskutil info -plist "$volume" | plutil -extract Internal raw -o - -)" == false ]] ||
    { echo "External physical volume required" >&2; exit 1; }
}
check_mount
case "${1:-}" in
 start)
  [[ -x "$mysql/mysqld" && -x "$redis/redis-server" ]] || { echo "Missing SSD toolchains" >&2; exit 1; }
  [[ ! -e "$state" ]] || { echo "N0 state already exists. Inspect or archive it before starting." >&2; exit 1; }
  mkdir -p "$state/mysql" "$state/redis" "$state/tmp"
  chmod 700 "$state"
  umask 077
  dbpass="$(openssl rand -hex 24)"
  redispass="$(openssl rand -hex 24)"
  jwt="$(openssl rand -base64 32 | tr -d '\n')"
  adminjwt="$(openssl rand -base64 64 | tr -d '\n')"
  fixture="$(openssl rand -hex 16)"
  # Keep credentials in this private file and never print it.
  cat > "$state/env" <<ENV
export N0_FIXTURE_PASSWORD=$fixture
export MYSQL_PWD=$dbpass
export GYMMASTER_DB_USERNAME=root
export GYMMASTER_DB_PASSWORD=$dbpass
export GYM_DB_USERNAME=root
export GYM_DB_PASSWORD=$dbpass
export GYMMASTER_DB_URL='jdbc:mysql://127.0.0.1:13306/gymmaster_ci?serverTimezone=Asia/Shanghai&useUnicode=true&characterEncoding=utf8&useSSL=false&allowPublicKeyRetrieval=true'
export GYM_DB_URL='jdbc:mysql://127.0.0.1:13306/gymadmin_ci?serverTimezone=Asia/Shanghai&useUnicode=true&characterEncoding=utf8&useSSL=false&allowPublicKeyRetrieval=true'
export GYMMASTER_REDIS_HOST=127.0.0.1 GYMMASTER_REDIS_PORT=16379 GYMMASTER_REDIS_PASSWORD=$redispass
export SPRING_REDIS_HOST=127.0.0.1 SPRING_REDIS_PORT=16379 SPRING_REDIS_PASSWORD=$redispass
export GYM_REDIS_PASSWORD=$redispass GYMMASTER_JWT_KEY=$jwt GYM_ADMIN_TOKEN_SECRET=$adminjwt
export GYM_OPERATIONS_ADMIN_ACCESS_URL=http://127.0.0.1:18080/gym/operations/access
export GYM_UPLOAD_PATH='$state/uploads'
ENV
  "$mysql/mysqld" --no-defaults --initialize-insecure --basedir="$root/.dev/toolchain/mysql" \
    --datadir="$state/mysql" --log-error="$state/mysql-init.log"
  "$mysql/mysqld" --no-defaults --daemonize --basedir="$root/.dev/toolchain/mysql" \
    --datadir="$state/mysql" --bind-address=127.0.0.1 --port=13306 --mysqlx=OFF \
    --socket="$state/mysql.sock" --pid-file="$state/mysql.pid" --log-error="$state/mysql.log" \
    --tmpdir="$state/tmp" --skip-log-bin --local-infile=0 --secure-file-priv=NULL
  MYSQL_PWD= "$mysql/mysql" --no-defaults --protocol=socket --socket="$state/mysql.sock" -uroot \
    -e "ALTER USER 'root'@'localhost' IDENTIFIED BY '$dbpass';"
  source "$state/env"
  cat > "$state/redis.conf" <<CONF
bind 127.0.0.1
port 16379
protected-mode yes
requirepass $redispass
daemonize yes
pidfile $state/redis.pid
logfile $state/redis.log
dir $state/redis
save ""
appendonly no
CONF
  "$redis/redis-server" "$state/redis.conf"
  echo "N0 services started on loopback 13306 and 16379."
  ;;
 stop)
  failed=0
  if [[ -f "$state/redis.pid" && -f "$state/env" ]]; then
    source "$state/env"
    expected="$(cat "$state/redis.pid")"
    actual="$(REDISCLI_AUTH="$GYM_REDIS_PASSWORD" "$redis/redis-cli" -h 127.0.0.1 -p 16379 INFO server 2>/dev/null | tr -d '\r' | sed -n 's/^process_id://p')" || actual=""
    if [[ "$actual" == "$expected" && -n "$actual" ]]; then
      REDISCLI_AUTH="$GYM_REDIS_PASSWORD" "$redis/redis-cli" -h 127.0.0.1 -p 16379 shutdown nosave
    else echo "Redis PID mismatch, left untouched" >&2; failed=1; fi
  fi
  if [[ -f "$state/mysql.pid" && -f "$state/env" ]]; then
    source "$state/env"
    expected="$(cat "$state/mysql.pid")"
    actual="$(ps -p "$expected" -o command= || true)"
    if [[ "$actual" == *"--datadir=$state/mysql"* ]]; then
      "$mysql/mysqladmin" --no-defaults --protocol=socket --socket="$state/mysql.sock" -uroot shutdown || failed=1
    else echo "MySQL PID mismatch, left untouched" >&2; failed=1; fi
  fi
  [[ "$failed" == 0 ]] || exit 1
  echo "N0 owned services stopped."
  ;;
 status)
  for f in mysql redis; do
    if [[ -f "$state/$f.pid" ]] && kill -0 "$(cat "$state/$f.pid")" 2>/dev/null; then echo "$f running"; else echo "$f stopped"; fi
  done
  ;;
 *) echo "Usage: $0 start|stop|status" >&2; exit 2 ;;
esac
