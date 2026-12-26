#!/usr/bin/env python3
"""D7 安全冒烟：SQLi / XSS 数据 / 越权 / 敏感字段 / 安全头 / 会话固定 / mass assignment。"""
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

    def call(self, method, path, form=None, raw_body=None, ctype=None):
        data = raw_body
        if form is not None:
            data = urllib.parse.urlencode(form).encode("utf-8")
        req = urllib.request.Request(BASE + path, data=data, method=method)
        if form is not None:
            req.add_header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
        if ctype is not None:
            req.add_header("Content-Type", ctype)
        try:
            with self.opener.open(req, timeout=20) as r:
                raw = r.read()
                try:
                    body = json.loads(raw) if raw else None
                except Exception:
                    body = None
                return r.status, body, dict(r.headers), raw
        except urllib.error.HTTPError as e:
            raw = e.read()
            try:
                body = json.loads(raw) if raw else None
            except Exception:
                body = None
            return e.code, body, dict(e.headers), raw

    def login(self, u, p):
        st, b, _, _ = self.call("POST", "/api/sessions", {"username": u, "password": p})
        assert st == 201, (u, st, b)


def main():
    print("== D7 安全冒烟测试:", BASE)

    # ---------- SQL 注入 ----------
    for username, pw in [
        ("admin' -- ", "x"),
        ("' OR '1'='1", "x"),
        ("admin' OR '1'='1' -- ", "anything"),
    ]:
        c = Client()
        st, b, _, _ = c.call("POST", "/api/sessions", {"username": username, "password": pw})
        check("SQLi 登录 %r → 401" % username[:20], st == 401, (st, b))

    c = Client(); c.login("20260001", "demo123")
    st, b, _, _ = c.call("GET", "/api/tickets?keyword=" + urllib.parse.quote("' OR '1'='1"))
    check("搜索框 SQLi → 200 且 0 条（没有全表泄漏）", st == 200 and b["data"]["total"] == 0, (st, b and b.get("data", {}).get("total")))
    st, b, _, _ = c.call("GET", "/api/tickets?status=" + urllib.parse.quote("PENDING' OR '1'='1"))
    check("status SQLi → 400", st == 400, st)
    st, b, _, _ = c.call("GET", "/api/tickets?categoryId=" + urllib.parse.quote("1 OR 1=1"))
    check("categoryId SQLi → 400", st == 400, st)
    st, b, _, _ = c.call("GET", "/api/tickets/" + urllib.parse.quote("1 OR 1=1"))
    check("路径参数 SQLi → 404", st == 404, st)
    st, b, _, _ = c.call("POST", "/api/sessions", {"username": "x" * 10000, "password": "y"})
    check("超长 username → 400", st == 400, st)

    # ---------- 输出不含 password_hash ----------
    st, b, _, raw = c.call("GET", "/api/sessions/current")
    check("当前用户响应不含 password", b"password" not in raw.lower(), raw[:80])
    admin = Client(); admin.login("admin", "admin123")
    st, b, _, raw = admin.call("GET", "/api/users")
    check("/api/users 不含 password", st == 200 and b"password" not in raw.lower(), st)

    # ---------- 安全响应头 ----------
    st, b, h, _ = c.call("GET", "/api/sessions/current")
    low = {k.lower(): v for k, v in h.items()}
    check("X-Content-Type-Options: nosniff", low.get("x-content-type-options") == "nosniff", low.get("x-content-type-options"))
    check("X-Frame-Options: DENY", low.get("x-frame-options") == "DENY", low.get("x-frame-options"))
    check("Referrer-Policy: no-referrer", low.get("referrer-policy") == "no-referrer", low.get("referrer-policy"))

    # ---------- 会话固定：登录后 JSESSIONID 变 ----------
    jar2 = http.cookiejar.CookieJar()
    op2 = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(jar2))
    def login2():
        r = op2.open(urllib.request.Request(BASE + "/api/sessions",
            data=urllib.parse.urlencode({"username": "20260001", "password": "demo123"}).encode(), method="POST"))
        return dict(r.headers).get("Set-Cookie", "")
    sc1 = login2()
    cookies1 = [ck.value for ck in jar2]
    sc2 = login2()
    cookies2 = [ck.value for ck in jar2]
    check("重复登录后 JSESSIONID 改变（防会话固定）", cookies1 and cookies2 and cookies1 != cookies2, (cookies1, cookies2))
    check("Set-Cookie 带 HttpOnly", "HttpOnly" in sc1, sc1[:120])

    # ---------- mass assignment：提交 status/version/reporterId 被忽略 ----------
    st, b, _, _ = c.call("POST", "/api/tickets", {
        "title": "D7安全测试：mass assignment", "description": "x", "categoryId": "1",
        "location": "D7安全测试点", "building": "其他", "priority": "NORMAL",
        "status": "CLOSED", "version": "999", "reporterId": "1", "rating": "5", "assigneeId": "2"})
    check("mass assignment 被忽略：仍 PENDING/version0/报修人自己",
          st == 201 and b["data"]["status"] == "PENDING" and b["data"]["version"] == 0
          and b["data"]["reporterId"] == 4 and b["data"]["assigneeId"] is None, (st, b.get("data", {}).get("status")))
    tid = b["data"]["id"]

    # ---------- XSS：标题/描述里的脚本原样保存（前端用 textContent 显示） ----------
    xss_title = "<script>window.__xss=1</script>"
    xss_desc = "<img src=x onerror=\"window.__xss2=1\">"
    st, b, _, _ = c.call("POST", "/api/tickets", {
        "title": xss_title, "description": xss_desc, "categoryId": "1",
        "location": "D7安全测试点", "building": "其他", "priority": "NORMAL"})
    check("XSS 字符串作为数据保存（201，不报错）", st == 201 and b["data"]["title"] == xss_title, (st, b.get("data", {}).get("title")))
    xss_tid = b["data"]["id"]
    st, b, _, _ = c.call("GET", "/api/tickets/%s" % xss_tid)
    check("详情原样返回字符串（JSON，非 HTML）", st == 200 and b["data"]["title"] == xss_title, st)
    with open("/tmp/d7_xss_tid.txt", "w") as f:
        f.write(str(xss_tid))

    # ---------- 越权（对象级） ----------
    c2 = Client(); c2.login("20260002", "demo456")
    st, b, _, _ = c2.call("GET", "/api/tickets/%s" % tid)
    check("别的学生看这张单 → 403", st == 403, st)
    st, b, _, _ = c.call("POST", "/api/tickets/%s/transitions" % tid, {"action": "ASSIGN", "assigneeId": "2"})
    check("学生 ASSIGN → 403", st == 403, st)
    st, b, _, _ = c2.call("GET", "/api/users")
    check("学生看用户列表 → 403", st == 403, st)

    # ---------- 未登录访问 ----------
    for path in ["/api/tickets", "/api/stats/overview", "/api/notifications", "/api/categories"]:
        st, _, _, _ = Client().call("GET", path)
        check("未登录 GET %s → 401" % path, st == 401, st)

    print("\n结果: %d passed, %d failed" % (PASS, FAIL))
    return 0 if FAIL == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
