#!/usr/bin/env python3
"""Verify the packaged API across two launches on a private, temporary PostgreSQL cluster."""
import argparse
import json
import os
import secrets
import socket
import subprocess
import tempfile
import time
import urllib.error
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from contextlib import contextmanager
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
JAR = ROOT / "target/volunteer-shift-hub-0.0.1-SNAPSHOT.jar"


def available_port():
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        return sock.getsockname()[1]


@contextmanager
def database():
    with tempfile.TemporaryDirectory(prefix="shift-hub-") as tmp:
        port = str(available_port())
        data = Path(tmp) / "data"
        password = secrets.token_urlsafe(32)
        env = {k: os.environ[k] for k in ("PATH", "HOME", "JAVA_HOME", "LANG") if k in os.environ}
        env.update(PGHOST="127.0.0.1", PGPORT=port, PGUSER="lab_verifier", PGPASSWORD=password,
                   PGDATABASE="postgres", DB_USERNAME="lab_verifier", DB_PASSWORD=password,
                   DB_URL=f"jdbc:postgresql://127.0.0.1:{port}/postgres", DB_DDL_AUTO="update")
        subprocess.run(["initdb", "-D", data, "-U", "lab_verifier", "--auth=scram-sha-256",
                        "--pwfile=/dev/stdin", "--encoding=UTF8", "--locale=C"], input=password + "\n",
                       env=env, text=True, stdout=subprocess.DEVNULL, check=True)
        subprocess.run(["pg_ctl", "-D", data, "-l", Path(tmp) / "postgres.log", "-w", "-o",
                        f"-h 127.0.0.1 -k {tmp} -p {port}", "start"], env=env, check=True)
        try:
            yield env
        finally:
            subprocess.run(["pg_ctl", "-D", data, "-w", "-m", "fast", "stop"], env=env, check=True)


def sql(env, statement):
    return subprocess.run(["psql", "-X", "-v", "ON_ERROR_STOP=1", "-At", "-c", statement],
                          env=env, text=True, capture_output=True)


@contextmanager
def running_app(env, jar=JAR):
    port = available_port()
    base = f"http://127.0.0.1:{port}/api"
    with (ROOT / "target/verify-api.log").open("a") as log:
        proc = subprocess.Popen(["java", "-jar", str(jar), f"--server.port={port}",
                                 "--server.address=127.0.0.1"], env=env, stdout=log, stderr=log)
    try:
        for _ in range(240):
            if proc.poll() is not None:
                raise RuntimeError("Application exited; see target/verify-api.log")
            try:
                with urllib.request.urlopen(base + "/profiles", timeout=2):
                    break
            except OSError:
                time.sleep(0.25)
        else:
            raise RuntimeError("Startup timed out; see target/verify-api.log")
        yield Api(base)
    finally:
        proc.terminate()
        try:
            proc.wait(timeout=15)
        except subprocess.TimeoutExpired:
            proc.kill()
            proc.wait()


class Api:
    def __init__(self, base):
        self.base = base
        self.checks = 0

    def exchange(self, method, path, body=None, raw=None, media="application/json"):
        data = json.dumps(body).encode() if body is not None else raw
        req = urllib.request.Request(self.base + path, method=method, data=data,
                                     headers={"Content-Type": media})
        try:
            response = urllib.request.urlopen(req, timeout=10)
        except urllib.error.HTTPError as error:
            response = error
        with response:
            assert response.headers.get_content_type() == "application/json", (method, path, response.status)
            return response.status, json.load(response), response.headers

    def request(self, method, path, expected, body=None, field=None, **options):
        status, result, headers = self.exchange(method, path, body, **options)
        assert status == expected, (method, path, body, status, expected, result)
        if status >= 400:
            assert set(result) == {"status", "message", "path", "errors"}, result
            assert result["status"] == status and result["path"] == "/api" + path.split("?")[0], result
            assert isinstance(result["message"], str) and result["message"], result
            assert isinstance(result["errors"], dict), result
            if field:
                assert any(key == field or key.startswith(field + "[") for key in result["errors"]), (field, result)
                assert all(isinstance(msg, str) and msg for msg in result["errors"].values()), result
            elif status != 400:
                assert not result["errors"], result
            if status == 405:
                assert "GET" in headers["Allow"], headers
        self.checks += 1
        return result


def page(api, path, rows, index=0, size=10, defaults=False):
    url = path
    if not defaults:
        url += ("&" if "?" in path else "?") + f"page={index}&size={size}"
    expected = {"content": rows[index * size:(index + 1) * size], "page": index, "size": size,
                "totalElements": len(rows), "totalPages": (len(rows) + size - 1) // size,
                "first": not rows or index == 0, "last": (index + 1) * size >= len(rows)}
    actual = api.request("GET", url, 200)
    assert actual == expected, (url, actual, expected)


def write_checks(api, path, original, invalid_fields):
    one = f"{path}/{original['id']}"
    valid = {key: value for key, value in original.items() if key != "id"}
    for method, route in (("POST", path), ("PUT", one), ("PATCH", one)):
        for field, values in invalid_fields.items():
            for value in [None, *values]:
                body = {field: value} if method == "PATCH" else dict(valid, **{field: value})
                api.request(method, route, 400, body, field)
            if method != "PATCH":
                api.request(method, route, 400, {k: v for k, v in valid.items() if k != field}, field)
        assert api.request("GET", one, 200) == original
    assert api.request("PATCH", one, 200, {}) == original
    for bad_id in ("0", "-1", "wat"):
        for method, body in (("GET", None), ("PUT", valid), ("PATCH", {})):
            api.request(method, f"{path}/{bad_id}", 400, body, "id")
    for method, body in (("GET", None), ("PUT", valid), ("PATCH", {})):
        api.request(method, path + "/99999999", 404, body)
    for malformed in (b"{", b"null", b"[]", b"", json.dumps(valid).encode() + b" {}"):
        api.request("POST", path, 400, raw=malformed)
    api.request("POST", path, 415, raw=b"text", media="text/plain")
    api.request("DELETE", one, 405)


def collection_checks(api, path, rows):
    page(api, path, rows, defaults=True)
    for index in (0, 1, 2, 10, 2147483647):
        page(api, path, rows, index, 2)
    page(api, path, rows, size=100)
    for query, field in (("page=-1", "page"), ("page=x", "page"), ("page=", "page"),
                         ("size=0", "size"), ("size=101", "size"), ("size=1.1", "size"), ("size=", "size")):
        api.request("GET", path + ("&" if "?" in path else "?") + query, 400, field=field)


def exercise(api, env):
    p = {"organizationName": "River Cleanup Collective", "email": "river-team@example.test",
         "mission": "Organizes riverside cleanups", "causes": ["cleanup"]}
    page(api, "/profiles", [], 3)
    page(api, "/listings", [], 3)
    first = api.request("POST", "/profiles", 201, p)
    pid = first["id"]
    assert first == dict(p, id=pid) and pid > 0
    s = {"title": "Riverside sorting shift", "description": "Saturday 09:00 at the east entrance",
         "tags": ["cleanup"], "ownerId": pid}
    shift = api.request("POST", "/listings", 201, s)
    sid = shift["id"]
    assert shift == dict(s, id=sid) and sid > 0
    bad_name = ["  ", " x ", "x" * 101, 42]
    bad_detail = [" ", " abcd ", "x" * 1001]
    bad_tags = ["cleanup", [None], [" "], ["x" * 41], ["cleanup"] * 11, [123]]
    write_checks(api, "/profiles", first, {"organizationName": bad_name,
                 "email": ["", "bad", "a@b", "x" * 249 + "@a.test"], "mission": bad_detail, "causes": bad_tags})
    write_checks(api, "/listings", shift, {"title": bad_name, "description": bad_detail,
                 "tags": bad_tags, "ownerId": [0, -2, "abc", "1", 1.5]})
    for path in ("/profiles/search", "/listings/search"):
        for query in ("", "?tag=", "?tag=%20%20", "?tag=" + "x" * 41):
            api.request("GET", path + query, 400, field="tag")
        page(api, path + "?tag=clean", [], 4)
    for value in ("0", "-1", "abc"):
        api.request("GET", "/listings/by-owner/" + value, 400, field="ownerId")
    missing = 99999999
    api.request("GET", f"/listings/by-owner/{missing}", 404)
    api.request("POST", "/listings", 404, dict(s, ownerId=missing))
    for method in ("PUT", "PATCH"):
        api.request(method, f"/listings/{sid}", 404, dict(s, title="Changed title", ownerId=missing))
        assert api.request("GET", f"/listings/{sid}", 200) == shift

    # Legal domain labels keep these addresses valid on either side of the API length limit.
    email = "a" * 64 + "@" + ".".join(["b" * 62, "c" * 62, "d" * 63])
    assert len(email) == 254
    saved = api.request("PATCH", f"/profiles/{pid}", 200, {"email": " " + email.upper() + " "})
    assert saved["email"] == email
    api.request("PATCH", f"/profiles/{pid}", 400, {"email": email.replace("b.", "bb.", 1)}, "email")
    assert api.request("GET", f"/profiles/{pid}", 200) == saved
    assert api.request("PATCH", f"/profiles/{pid}", 200, {"email": p["email"]}) == first

    tags = [" " + "x" * 40 + " ", "CLEANUP", "cleanup"] + [str(i) for i in range(7)]
    for path, row, full, name, detail, labels in (
            ("/profiles", first, p, "organizationName", "mission", "causes"),
            ("/listings", shift, s, "title", "description", "tags")):
        one = f"{path}/{row['id']}"
        for name_len, detail_len in ((2, 5), (100, 1000)):
            valid = dict(full, **{name: " " + "n" * name_len + " ", detail: " " + "d" * detail_len + " ",
                                  labels: tags})
            saved = api.request("PUT", one, 200, valid)
            assert saved == dict(row, **{name: valid[name].strip(), detail: valid[detail].strip(),
                                         labels: sorted({t.strip().lower() for t in tags})})
        assert api.request("PATCH", one, 200, {labels: []}) == dict(saved, **{labels: []})
        assert api.request("PUT", one, 200, full) == row
    first = api.request("PATCH", f"/profiles/{pid}", 200, {"mission": "Restoring rivers"})
    assert first == dict(p, id=pid, mission="Restoring rivers")
    shift = api.request("PATCH", f"/listings/{sid}", 200, {"description": "Sunday 10:00"})
    assert shift == dict(s, id=sid, description="Sunday 10:00")

    profiles = [first]
    shifts = [shift]
    for i in range(1, 6):
        tags = [] if i % 2 else ["cleanup"]
        profiles.append(api.request("POST", "/profiles", 201, dict(p, email=f"team{i}@example.test", causes=tags)))
        owner = pid if i % 2 == 0 else profiles[1]["id"]
        shifts.append(api.request("POST", "/listings", 201, dict(s, title=f"Shift {i}", ownerId=owner, tags=tags)))

    # Mixed-case rows from a direct writer can both match the same parent in a join.
    for table, record in (("organizer_profiles_tags", pid), ("volunteer_shifts_tags", sid)):
        sql(env, f"INSERT INTO {table} (record_id, tag) VALUES ({record}, 'CLEANUP')").check_returncode()
    profiles[0] = api.request("GET", f"/profiles/{pid}", 200)
    shifts[0] = api.request("GET", f"/listings/{sid}", 200)
    for path, rows in (("/profiles", profiles), ("/listings", shifts),
                       ("/profiles/search?tag=%20ClEaNuP%20", profiles[::2]),
                       ("/listings/search?tag=%20ClEaNuP%20", shifts[::2]),
                       (f"/listings/by-owner/{pid}", shifts[::2])):
        collection_checks(api, path, rows)
    page(api, f"/listings/by-owner/{profiles[-1]['id']}", [], 10)

    other = profiles[1]
    for method in ("POST", "PUT", "PATCH"):
        body = dict(p, email=p["email"].upper(), organizationName="Changed name", mission="Should roll back")
        path = "/profiles" if method == "POST" else f"/profiles/{other['id']}"
        api.request(method, path, 409, body)
        assert api.request("GET", f"/profiles/{other['id']}", 200) == other
    collision = sql(env, """INSERT INTO organizer_profiles (organization_name, email, mission)
                             VALUES ('Direct writer', 'RIVER-TEAM@EXAMPLE.TEST', 'Direct insert')""")
    assert collision.returncode and "ux_organizer_profiles_lower_email" in collision.stderr, collision.stderr
    with ThreadPoolExecutor(2) as workers:
        replies = list(workers.map(lambda email: api.exchange("POST", "/profiles", dict(p, email=email)),
                                   ["race@example.test", "RACE@example.test"]))
    assert sorted(status for status, _, _ in replies) == [201, 409], replies
    for status, body, _ in replies:
        if status == 409:
            assert body["status"] == 409 and body["path"] == "/api/profiles" and body["errors"] == {}, body
    api.checks += len(replies)
    assert api.request("GET", "/profiles", 200)["totalElements"] == len(profiles) + 1

    owner = other["id"]
    reassigned = api.request("PATCH", f"/listings/{sid}", 200, {"ownerId": owner})
    assert reassigned == dict(shifts[0], ownerId=owner)
    page(api, f"/listings/by-owner/{pid}", shifts[2::2])
    return profiles[0], reassigned


def verify_upgrade(lab02_jar):
    with database() as env:
        with running_app(env, lab02_jar) as old:
            # These one-character names were valid in Lab 02.
            profile = old.request("POST", "/profiles", 201, {"organizationName": "A", "email": "old@example.test",
                                  "mission": "Original mission", "causes": ["cleanup"]})
            shift = old.request("POST", "/listings", 201, {"title": "B", "description": "Original details",
                                "tags": ["cleanup"], "ownerId": profile["id"]})
        with running_app(env) as new:
            for route, row in (("/profiles", profile), ("/listings", shift)):
                path = f"{route}/{row['id']}"
                assert new.request("GET", path, 200) == row
                assert new.request("PATCH", path, 200, {}) == row
                page(new, route + "/search?tag=cleanup", [row])
            assert new.request("PATCH", f"/profiles/{profile['id']}", 200, {"mission": "Updated mission"}) == dict(
                profile, mission="Updated mission")
            assert new.request("PATCH", f"/listings/{shift['id']}", 200, {"tags": []}) == dict(shift, tags=[])
            conflict = sql(env, """INSERT INTO organizer_profiles (organization_name, email, mission)
                                   VALUES ('Second writer', 'OLD@EXAMPLE.TEST', 'Duplicate')""")
            assert conflict.returncode and "ux_organizer_profiles_lower_email" in conflict.stderr, conflict.stderr
            return old.checks + new.checks


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--lab02-jar", type=Path, help="also verify an in-place upgrade from this Lab 02 JAR")
    args = parser.parse_args()
    if not __debug__:
        raise SystemExit("Run without Python optimization so assertions are enabled")
    with database() as env:
        with running_app(env) as api:
            profile, shift = exercise(api, env)
            checks = api.checks
        with running_app(env) as restarted:
            for route, row in (("/profiles", profile), ("/listings", shift)):
                assert restarted.request("GET", f"{route}/{row['id']}", 200) == row
            owned = restarted.request("GET", f"/listings/by-owner/{shift['ownerId']}", 200)
            assert shift in owned["content"]
            checks += restarted.checks
    print(f"PASS: {checks} HTTP checks, PostgreSQL uniqueness and persistence across restart")
    if args.lab02_jar:
        upgraded = verify_upgrade(args.lab02_jar)
        print(f"PASS: {upgraded} additional HTTP checks across the Lab 02 to Lab 03 upgrade")


if __name__ == "__main__":
    main()
