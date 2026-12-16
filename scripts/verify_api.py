#!/usr/bin/env python3
"""Run against a disposable PostgreSQL database; starts and restarts the built JAR."""
import json
import os
import socket
import subprocess
import time
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
JAR = ROOT / "target/volunteer-shift-hub-0.0.1-SNAPSHOT.jar"
with socket.socket() as sock:
    sock.bind(("127.0.0.1", 0))
    port = sock.getsockname()[1]
BASE = f"http://127.0.0.1:{port}/api"
checks = 0

def request(method, path, expected, body=None):
    global checks
    data = None if body is None else json.dumps(body).encode()
    req = urllib.request.Request(BASE + path, data=data, method=method,
                                 headers={"Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(req, timeout=5) as response:
            status, raw = response.status, response.read()
    except urllib.error.HTTPError as exc:
        status, raw = exc.code, exc.read()
    assert status == expected, (method, path, status, expected, raw)
    checks += 1
    print(f"PASS {method} {path} -> {status}", flush=True)
    return json.loads(raw) if raw else None

def start():
    log = (ROOT / "target/verify-api.log").open("a")
    process = subprocess.Popen(["java", "-jar", str(JAR), f"--server.port={port}",
                                "--server.address=127.0.0.1"], cwd=ROOT, stdout=log, stderr=log)
    log.close()
    for _ in range(120):
        if process.poll() is not None:
            raise RuntimeError("Application exited; see target/verify-api.log")
        try:
            with urllib.request.urlopen(BASE + "/profiles", timeout=1):
                return process
        except (OSError, urllib.error.URLError):
            time.sleep(0.25)
    stop(process)
    raise RuntimeError("Application startup timed out")

def stop(process):
    process.terminate()
    try:
        process.wait(timeout=10)
    except subprocess.TimeoutExpired:
        process.kill()
        process.wait()

if os.environ.get("DB_DDL_AUTO", "update") != "update":
    raise SystemExit("Set DB_DDL_AUTO=update to verify restart persistence")

process = start()
try:
    p = {"organizationName": "River Cleanup Collective", "email": "river-team@example.test",
         "mission": "Organizes riverside cleanups", "causes": ["environment"]}
    a = request("POST", "/profiles", 201, p)
    pid = a["id"]
    assert set(a) == {"id", *p} and pid > 0
    assert request("GET", "/profiles", 200) == [a]
    assert request("GET", f"/profiles/{pid}", 200) == a
    assert request("GET", "/profiles/search?tag=EnViRoNmEnT", 200) == [a]
    assert request("GET", "/profiles/search?tag=env", 200) == []
    assert request("GET", f"/listings/by-owner/{pid}", 200) == []
    request("POST", "/profiles", 409, dict(p, email="RIVER-TEAM@EXAMPLE.TEST"))
    request("POST", "/profiles", 400, dict(p, email="bad"))
    request("POST", "/profiles", 400, dict(p, mission=" "))
    request("POST", "/profiles", 400, dict(p, causes=[None]))
    request("GET", "/profiles/99999999", 404)
    request("PUT", f"/profiles/{pid}", 400, {"mission": "incomplete"})
    updated = dict(p, mission="Organizes weekly cleanups", causes=["environment", "Community", "community"])
    a = request("PUT", f"/profiles/{pid}", 200, updated)
    assert a["id"] == pid and set(a["causes"]) == {"environment", "community"}
    before = a.copy()
    a = request("PATCH", f"/profiles/{pid}", 200, {"mission": "Restoring rivers", "email": None})
    assert a == dict(before, mission="Restoring rivers")
    request("PATCH", f"/profiles/{pid}", 400, {"organizationName": ""})
    assert request("GET", "/profiles/search?tag=COMMUNITY", 200) == [a]
    b = request("POST", "/profiles", 201, dict(p, organizationName="Other organizer", email="other@example.test"))
    bid = b["id"]
    request("PATCH", f"/profiles/{bid}", 409, {"email": p["email"]})
    s = {"title": "Riverside sorting shift", "description": "Saturday 09:00 at the east entrance",
         "tags": ["cleanup"], "ownerId": pid}
    listing = request("POST", "/listings", 201, s)
    sid = listing["id"]
    assert set(listing) == {"id", *s} and sid > 0
    assert request("GET", "/listings", 200) == [listing]
    assert request("GET", f"/listings/{sid}", 200) == listing
    assert request("GET", "/listings/search?tag=CLEANUP", 200) == [listing]
    assert request("GET", "/listings/search?tag=clean", 200) == []
    assert request("GET", f"/listings/by-owner/{pid}", 200) == [listing]
    assert request("GET", f"/listings/by-owner/{bid}", 200) == []
    request("GET", "/listings/by-owner/99999999", 404)
    request("GET", "/listings/99999999", 404)
    request("POST", "/listings", 404, dict(s, ownerId=99999999))
    request("POST", "/listings", 400, dict(s, title=""))
    request("POST", "/listings", 400, dict(s, ownerId=None))
    request("PUT", f"/listings/{sid}", 400, {"title": "incomplete"})
    listing = request("PUT", f"/listings/{sid}", 200,
                      dict(s, title="Riverside sorting", tags=["cleanup", "CLEANUP", "river"]))
    assert listing["id"] == sid and set(listing["tags"]) == {"cleanup", "river"}
    before = listing.copy()
    listing = request("PATCH", f"/listings/{sid}", 200, {"description": "Sunday 10:00", "tags": None})
    assert listing == dict(before, description="Sunday 10:00")
    request("PATCH", f"/listings/{sid}", 404, {"ownerId": 99999999})
    assert request("GET", f"/listings/{sid}", 200) == listing
    listing = request("PATCH", f"/listings/{sid}", 200, {"ownerId": bid})
    assert listing["ownerId"] == bid
    assert request("GET", f"/listings/by-owner/{pid}", 200) == []
    assert request("GET", f"/listings/by-owner/{bid}", 200) == [listing]
    assert request("GET", "/listings/search?tag=RIVER", 200) == [listing]
    request("GET", "/listings/search?tag=", 400)
    stop(process)
    process = start()
    assert request("GET", f"/profiles/{pid}", 200) == a
    assert request("GET", f"/listings/{sid}", 200) == listing
    assert request("GET", f"/listings/by-owner/{bid}", 200) == [listing]
    print(f"PASS: {checks} HTTP checks, including persistence across application restart", flush=True)
finally:
    stop(process)
