#!/usr/bin/env python3
"""Exercise only the loopback N0 services with synthetic credentials."""
import json
import os
import urllib.error
import urllib.request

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
call(MEMBER, "/ops/v1/venue/getAvailableVenues", status=401)
call(MEMBER, "/ops/v1/venue/getAvailableVenues", token=member, status=401)
for path in ("/ops/v1/venue/getAvailableVenues", "/ops/v1/until/allCourses", "/ops/v1/reservation/page"):
    assert call(MEMBER, path, token=reader)["code"] == 1
    call(MEMBER, path, token=none, status=403)
edit = {"vid": 1, "price": 41, "description": "Synthetic edit"}
call(MEMBER, "/ops/v1/venue/edit", "PUT", edit, reader, 403)
assert call(MEMBER, "/ops/v1/venue/edit", "PUT", edit, editor)["code"] == 1
assert call(MEMBER, "/ops/v1/venue/edit", "PUT", {**edit, "price": 40}, admin)["code"] == 1
course = {"coaid": 1, "price": 20, "type": "Fixture", "description": "Synthetic course",
          "courseFacility": 1, "courseVenue": 1, "capability": 1}
call(MEMBER, "/ops/v1/until/addCourse", "POST", course, reader, 403)
created = call(MEMBER, "/ops/v1/until/addCourse", "POST", course, editor)["data"]
assert isinstance(created, int)
call(MEMBER, "/ops/v1/until/updateCourse", "PUT",
     {"couid": created, "price": 21, "type": "Fixture", "capability": 1, "description": "Updated"}, editor)
call(MEMBER, "/ops/v1/until/Course/Delete/" + str(created), "DELETE", token=editor)
for path in ("/coach/page", "/employee/page", "/manager/page", "/reservation/page", "/until/allPosts"):
    call(MEMBER, path, token=member, status=403)
call(MEMBER, "/reservation/update", "PUT", {}, admin, 401)
call(MEMBER, "/reservation/update", "PUT", {}, member, 403)
assert call(MEMBER, "/until/coaches")["data"][0].keys() >= {"cid", "cname"}
print("N0 HTTP identity, permission and legacy-route checks passed.")
