#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd -P)"
state="$root/.dev/n0"
source "$state/env"
mysql="$root/.dev/toolchain/mysql/bin/mysql"
args=(--no-defaults --protocol=socket "--socket=$state/mysql.sock" -uroot)
actual="$("$mysql" "${args[@]}" -N -e 'SELECT @@datadir')"
[[ "${actual%/}" == "$state/mysql" ]] || { echo "Refusing non-N0 database" >&2; exit 1; }
if [[ "${1:-}" == "--fixtures-only" ]]; then
  for table in customer facility venue coach course; do
    count="$("$mysql" "${args[@]}" gymmaster_ci -N -e "SELECT COUNT(*) FROM $table")"
    [[ "$count" == 0 ]] || { echo "Refusing nonempty fixture tables" >&2; exit 1; }
  done
  count="$("$mysql" "${args[@]}" -N -e "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='gymadmin_ci'")"
  [[ "$count" == 0 ]] || { echo "Refusing nonempty admin schema" >&2; exit 1; }
else
  count="$("$mysql" "${args[@]}" -N -e "SELECT COUNT(*) FROM information_schema.schemata WHERE schema_name IN ('gymmaster_ci','gymadmin_ci')")"
  [[ "$count" == 0 ]] || { echo "N0 schemas already exist; inspect before continuing" >&2; exit 1; }
  "$mysql" "${args[@]}" -e 'CREATE DATABASE gymmaster_ci CHARACTER SET utf8mb4; CREATE DATABASE gymadmin_ci CHARACTER SET utf8mb4;'
  "$mysql" "${args[@]}" gymmaster_ci < "$root/gymMaster/src/test/resources/mobile-test-schema.sql"
  "$mysql" "${args[@]}" gymmaster_ci < "$root/gymMaster/migrations/20261220_mobile_booking.sql"
fi
jar="$root/.dev/cache/maven/org/springframework/security/spring-security-crypto/5.7.14/spring-security-crypto-5.7.14.jar"
hash="$(bash "$root/scripts/dev-exec.sh" java -cp "$jar" "$root/scripts/fixtures/HashPassword.java")"
export N0_HASH="$hash"
for domain in admin member; do
  python3 -c 'import os,sys; sys.stdout.write(sys.stdin.read().replace("__HASH__",os.environ["N0_HASH"]))' \
    < "$root/scripts/fixtures/n0-$domain.sql" | "$mysql" "${args[@]}" "gym$([[ "$domain" == admin ]] && echo admin || echo master)_ci"
done
"$mysql" "${args[@]}" gymadmin_ci < "$root/scripts/fixtures/n0-admin-navigation.sql"
"$mysql" "${args[@]}" gymadmin_ci < "$root/scripts/fixtures/n0-admin-dictionary.sql"
"$mysql" "${args[@]}" gymadmin_ci < "$root/scripts/fixtures/n0-admin-jobs.sql"
quartz="$root/.dev/cache/maven/org/quartz-scheduler/quartz/2.3.2/quartz-2.3.2.jar"
unzip -p "$quartz" org/quartz/impl/jdbcjobstore/tables_mysql_innodb.sql | sed 's/qrtz_/QRTZ_/g' | \
  "$mysql" "${args[@]}" gymadmin_ci
echo "Synthetic N0 schemas initialized."
