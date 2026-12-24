#!/usr/bin/env python3
"""D2 认证接口冒烟测试：python3 scripts/smoke_auth.py [baseUrl]"""
import http.cookiejar
import json
import sys
import urllib.error
import urllib.parse
import urllib.request

BASE = (sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080/repair-system").rstrip("/")

PASS = 0
FAIL = 0


def check(name, cond, detail=""):
    global PASS, FAIL
    if cond:
        PASS += 1
        print("  PASS  " + name)
    else:
        FAIL += 1
        print("  FAIL  " + name + (" :: " + str(detail) if detail else ""))


class Client:
    def __init__(self):
        self.jar = http.cookiejar.CookieJar()
        self.opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.jar))

    def call(self, method, path, form=None):
        data = urllib.parse.urlencode(form).encode("utf-8") if form is not None else None
        req = urllib.request.Request(self.base + path, data=data, method=method)
        if form is not None:
            req.add_header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
        try:
            with self.opener.open(req, timeout=8) as r:
                raw = r.read().decode("utf-8", "replace")
                return r.status, (json.loads(raw) if raw else None), dict(r.headers)
        except urllib.error.HTTPError as e:
            raw = e.read().decode("utf-8", "replace")
            try:
                body = json.loads(raw) if raw else None
            except Exception:
                body = raw
            return e.code, body, dict(e.headers)

    base = BASE


def main():
    print("== D2 认证接口冒烟测试:", BASE)

    # 1. 未登录访问 current → 401
    c = Client()
    st, body, _ = c.call("GET", "/api/sessions/current")
    check("未登录 GET current → 401", st == 401 and body.get("code") == "UNAUTHORIZED", (st, body))

    # 2. 正确登录 → 201 + 用户 JSON
    st, body, hdr = c.call("POST", "/api/sessions", {"username": "admin", "password": "admin123"})
    check("admin 登录 → 201", st == 201 and body.get("code") == "SUCCESS", (st, body))
    check("登录返回 role=ADMIN", body and body.get("data", {}).get("role") == "ADMIN", body)
    check("登录响应不含 password_hash", "password" not in json.dumps(body).lower(), body)

    # 3. 带 Cookie 的 current → 200
    st, body, _ = c.call("GET", "/api/sessions/current")
    check("登录后 GET current → 200", st == 200 and body["data"]["username"] == "admin", (st, body))

    # 4. 错误密码 → 401
    st, body, _ = c.call("POST", "/api/sessions", {"username": "admin", "password": "wrong"})
    check("错误密码 → 401 INVALID_CREDENTIALS",
          st == 401 and body.get("code") == "INVALID_CREDENTIALS", (st, body))

    # 5. 缺参数 → 400
    st, body, _ = c.call("POST", "/api/sessions", {"username": "admin"})
    check("缺 password → 400", st == 400 and body.get("code") == "INVALID_PARAMETER", (st, body))

    # 6. 不存在的用户 → 401
    st, body, _ = c.call("POST", "/api/sessions", {"username": "nobody", "password": "x"})
    check("不存在的用户 → 401", st == 401 and body.get("code") == "INVALID_CREDENTIALS", (st, body))

    # 7. 退出 → 204，之后旧 Cookie 失效
    st, _, _ = c.call("DELETE", "/api/sessions/current")
    check("DELETE current → 204", st == 204, st)
    st, body, _ = c.call("GET", "/api/sessions/current")
    check("退出后用旧 Cookie → 401", st == 401, (st, body))

    # 8. 5 个种子账号都能登录且角色正确
    accounts = [
        ("admin", "admin123", "ADMIN"),
        ("tech01", "tech123", "TECHNICIAN"),
        ("tech02", "tech123", "TECHNICIAN"),
        ("20260001", "demo123", "STUDENT"),
        ("20260002", "demo456", "STUDENT"),
    ]
    for username, password, role in accounts:
        cc = Client()
        st, body, _ = cc.call("POST", "/api/sessions", {"username": username, "password": password})
        check("登录 %s → 201 / %s" % (username, role),
              st == 201 and body and body.get("data", {}).get("role") == role, (st, body))

    # 9. 角色守卫：学生不能看用户列表；管理员可以
    sc = Client()
    sc.call("POST", "/api/sessions", {"username": "20260001", "password": "demo123"})
    st, body, _ = sc.call("GET", "/api/users")
    check("学生 GET /api/users → 403", st == 403 and body.get("code") == "FORBIDDEN", (st, body))

    ac = Client()
    ac.call("POST", "/api/sessions", {"username": "admin", "password": "admin123"})
    st, body, _ = ac.call("GET", "/api/users")
    check("管理员 GET /api/users → 200（5 人，无 password）",
          st == 200 and len(body.get("data", [])) == 5 and "password" not in json.dumps(body).lower(), (st, body))
    st, body, _ = ac.call("GET", "/api/users?role=TECHNICIAN")
    check("GET /api/users?role=TECHNICIAN → 2 名维修工",
          st == 200 and len(body.get("data", [])) == 2, (st, body))
    st, body, _ = ac.call("GET", "/api/users?role=BAD")
    check("GET /api/users?role=BAD → 400", st == 400, (st, body))

    # 10. 安全响应头
    st, body, hdr = ac.call("GET", "/api/sessions/current")
    low = {k.lower(): v for k, v in hdr.items()}
    check("X-Content-Type-Options: nosniff", low.get("x-content-type-options") == "nosniff", low)
    check("X-Frame-Options: DENY", low.get("x-frame-options") == "DENY", low)

    # 11. 方法不对 → 405
    st, body, hdr = Client().call("GET", "/api/sessions")
    check("GET /api/sessions → 405", st == 405, (st, body))

    print("\n结果: %d passed, %d failed" % (PASS, FAIL))
    return 0 if FAIL == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
