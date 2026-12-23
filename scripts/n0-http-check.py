#!/usr/bin/env python3
"""Exercise only the loopback N0 services with synthetic credentials."""
import json
import os
import signal
import subprocess
import sys
import time
import uuid
from datetime import datetime, timedelta
from zoneinfo import ZoneInfo
import urllib.error
import urllib.request
from pathlib import Path

ADMIN = "http://127.0.0.1:18080"
MEMBER = "http://127.0.0.1:18087"
password = os.environ["N0_FIXTURE_PASSWORD"]


def call(base, path, method="GET", body=None, token=None, status=200):
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    req = urllib.request.Request(base + path, data=None if body is None else json.dumps(body).encode(),
                                 headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=12) as response:
            actual, data = response.status, response.read()
    except urllib.error.HTTPError as error:
        actual, data = error.code, error.read()
    assert actual == status, f"{method} {path}: expected {status}, got {actual}"
    return json.loads(data) if data and data[:1] in (b"{", b"[") else None


def login(base, path, username):
    result = call(base, path, "POST", {"username": username, "password": password})
    token = result.get("token") if base == ADMIN else result.get("data", {}).get("token")
    assert token, f"Login failed for {username}"
    return token


admin = login(ADMIN, "/login", "fixture-admin")
reader = login(ADMIN, "/login", "fixture-reader")
editor = login(ADMIN, "/login", "fixture-editor")
none = login(ADMIN, "/login", "fixture-none")
member = login(MEMBER, "/loginCus/login", "fixture-member")
if len(sys.argv) == 3 and sys.argv[1] == "--stop-owned-admin":
    os.kill(int(sys.argv[2]), signal.SIGTERM)
    time.sleep(2)
    call(MEMBER, "/ops/v1/venue/edit", "PUT", {"vid": 1, "price": 42}, editor, 503)
    mysql = Path(__file__).resolve().parents[1] / ".dev/toolchain/mysql/bin/mysql"
    price = subprocess.check_output([str(mysql), "--no-defaults", "-h127.0.0.1", "-P13306",
                                     "-uroot", "-N", "gymmaster_ci", "-e", "SELECT price FROM venue WHERE vid=1"], text=True)
    assert price.strip() == "40"
    print("Admin service outage rejected writes.")
    sys.exit(0)
call(MEMBER, "/ops/v1/venue/getAvailableVenues", status=401)
call(MEMBER, "/ops/v1/venue/getAvailableVenues", token=member, status=401)
for path in ("/ops/v1/venue/getAvailableVenues", "/ops/v1/until/allCourses", "/ops/v1/reservation/page"):
    assert call(MEMBER, path, token=reader)["code"] == 1
    call(MEMBER, path, token=none, status=403)
edit = {"vid": 1, "price": 41, "description": "Synthetic edit"}
call(MEMBER, "/ops/v1/venue/edit", "PUT", edit, reader, 403)
assert call(MEMBER, "/ops/v1/venue/edit", "PUT", edit, editor)["code"] == 1
assert call(MEMBER, "/ops/v1/venue/edit", "PUT", {**edit, "price": 40}, admin)["code"] == 1
for price in (None, -1, "missing"):
    invalid = {"vid": 1, "description": "Must not be saved"}
    if price != "missing":
        invalid["price"] = price
    call(MEMBER, "/ops/v1/venue/edit", "PUT", invalid, editor, 400)
    call(MEMBER, "/ops/v1/until/updateCourse", "PUT",
         {"couid": 1, "type": "Fixture", "capability": 1,
          **({} if price == "missing" else {"price": price})}, editor, 400)
    call(MEMBER, "/ops/v1/until/addCourse", "POST",
         {"coaid": 1, "type": "Fixture", "courseFacility": 1, "courseVenue": 1,
          "capability": 1, **({} if price == "missing" else {"price": price})}, editor, 400)

def sql(database, statement):
    mysql = Path(__file__).resolve().parents[1] / ".dev/toolchain/mysql/bin/mysql"
    return subprocess.check_output([str(mysql), "--no-defaults", "-h127.0.0.1", "-P13306",
                                    "-uroot", "-N", database, "-e", statement], text=True).strip()

assert sql("gymmaster_ci", "SELECT price FROM venue WHERE vid=1") == "40"
assert sql("gymmaster_ci", "SELECT price FROM course WHERE couid=1")
try:
    sql("gymadmin_ci", "DELETE FROM sys_role_menu WHERE role_id=3 AND menu_id=13")
    call(MEMBER, "/ops/v1/venue/edit", "PUT", edit, editor, 403)
    assert sql("gymmaster_ci", "SELECT price FROM venue WHERE vid=1") == "40"
finally:
    sql("gymadmin_ci", "INSERT IGNORE INTO sys_role_menu VALUES (3,13)")
course = {"coaid": 1, "price": 20, "type": "Fixture", "description": "Synthetic course",
          "courseFacility": 1, "courseVenue": 1, "capability": 1}
call(MEMBER, "/ops/v1/until/addCourse", "POST", course, reader, 403)
created = call(MEMBER, "/ops/v1/until/addCourse", "POST", course, editor)["data"]
assert isinstance(created, int)
call(MEMBER, "/ops/v1/until/updateCourse", "PUT",
     {"couid": created, "price": 21, "type": "Fixture", "capability": 1, "description": "Updated"}, editor)
call(MEMBER, "/ops/v1/until/Course/Delete/" + str(created), "DELETE", token=editor)
slot = {"venueId": 1, "date": (datetime.now(ZoneInfo("Asia/Shanghai")) + timedelta(days=1)).date().isoformat(),
        "period": 1}
call(MEMBER, "/ops/v1/reservation/block", "POST", slot, reader, 403)
block_id = call(MEMBER, "/ops/v1/reservation/block", "POST", slot, editor)["data"]
assert call(MEMBER, "/ops/v1/reservation/block", "POST", slot, editor)["data"] == block_id
call(MEMBER, f"/ops/v1/reservation/unblock?venueId=1&blockId={block_id}", "PUT", token=editor)
quote = call(MEMBER, "/mobile/v1/bookings/quote", "POST", slot, member)["data"]
booking = {**slot, "requestId": quote["requestId"], "accountId": 201, "expectedAmount": quote["amount"]}
call(MEMBER, "/mobile/v1/bookings", "POST", {**booking, "accountId": 999}, member, 422)
call(MEMBER, "/mobile/v1/bookings", "POST", {**booking, "expectedAmount": 1}, member, 422)
receipt = call(MEMBER, "/mobile/v1/bookings", "POST", booking, member)["data"]
assert call(MEMBER, "/mobile/v1/bookings", "POST", booking, member)["data"] == receipt
assert sql("gymmaster_ci", "SELECT COUNT(*) FROM bill") == "1"
assert sql("gymmaster_ci", "SELECT balance FROM account WHERE aid=201") == "60.00"
call(MEMBER, f"/ops/v1/reservation/unblock?venueId=1&blockId={block_id}", "PUT", token=editor)
for path in ("/coach/page", "/employee/page", "/manager/page", "/reservation/page", "/until/allPosts"):
    call(MEMBER, path, token=member, status=403)
call(MEMBER, "/reservation/update", "PUT", {}, admin, 401)
call(MEMBER, "/reservation/update", "PUT", {}, member, 403)
assert call(MEMBER, "/until/coaches")["data"][0].keys() >= {"cid", "cname"}
print("N0 HTTP identity, permission and legacy-route checks passed.")
