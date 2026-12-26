#!/usr/bin/env python3
"""D3 报修单接口冒烟测试：python3 scripts/smoke_tickets.py [baseUrl]"""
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
        req = urllib.request.Request(BASE + path, data=data, method=method)
        if form is not None:
            req.add_header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
        try:
            with self.opener.open(req, timeout=10) as r:
                raw = r.read().decode("utf-8", "replace")
                return r.status, (json.loads(raw) if raw else None), dict(r.headers)
        except urllib.error.HTTPError as e:
            raw = e.read().decode("utf-8", "replace")
            try:
                body = json.loads(raw) if raw else None
            except Exception:
                body = raw
            return e.code, body, dict(e.headers)

    def login(self, username, password):
        return self.call("POST", "/api/sessions", {"username": username, "password": password})


def main():
    print("== D3 报修单接口冒烟测试:", BASE)

    # 未登录
    anon = Client()
    st, body, _ = anon.call("GET", "/api/tickets")
    check("未登录 GET /api/tickets → 401", st == 401, (st, body))

    # 学生登录 + 分类
    stu = Client()
    stu.login("20260001", "demo123")
    st, body, _ = stu.call("GET", "/api/categories")
    cats = body.get("data", []) if isinstance(body, dict) else []
    check("GET /api/categories → 200（>=6 个）", st == 200 and len(cats) >= 6, (st, body))

    # 提交报修
    st, body, hdr = stu.call("POST", "/api/tickets", {
        "title": "测试报修：图书馆水龙头漏水",
        "description": "水龙头一直滴水，地面湿滑。",
        "categoryId": "1",
        "location": "图书馆 2F 东侧卫生间",
        "building": "图书馆",
        "priority": "HIGH",
    })
    check("学生提交报修 → 201", st == 201, (st, body))
    data = body.get("data", {}) if isinstance(body, dict) else {}
    tid = data.get("id")
    check("新单 status=PENDING, version=0", data.get("status") == "PENDING" and data.get("version") == 0, data)
    check("新单 ticketNo 形如 R…-0001", isinstance(data.get("ticketNo"), str) and data["ticketNo"].startswith("R"), data.get("ticketNo"))
    check("新单有 dueAt（HIGH=24h）", bool(data.get("dueAt")), data.get("dueAt"))
    check("新单分类名=水电维修", data.get("categoryName") == "水电维修", data.get("categoryName"))
    check("201 带 Location 头", str(hdr.get("Location", "")).endswith("/api/tickets/%s" % tid), hdr.get("Location"))

    # 列表
    st, body, _ = stu.call("GET", "/api/tickets")
    items = body.get("data", {}).get("items", [])
    check("学生 GET /api/tickets → 200 且含新单", st == 200 and any(x["id"] == tid for x in items), (st, items[:1]))
    check("学生列表全部是自己的", all(x["reporterId"] == 4 for x in items), [x.get("reporterId") for x in items][:5])
    st, body, _ = stu.call("GET", "/api/tickets?status=PENDING")
    check("?status=PENDING 只含 PENDING", st == 200 and all(x["status"] == "PENDING" for x in body["data"]["items"]), st)
    st, body, _ = stu.call("GET", "/api/tickets?keyword=" + urllib.parse.quote("测试报修"))
    check("?keyword=测试报修 能搜到新单", st == 200 and any(x["id"] == tid for x in body["data"]["items"]), st)

    # 详情 + 时间线
    st, body, _ = stu.call("GET", "/api/tickets/%s" % tid)
    t = body.get("data", {}) if isinstance(body, dict) else {}
    check("GET detail → 200", st == 200 and t.get("id") == tid, (st, body))
    ev = t.get("events", [])
    check("详情 events 有 1 条 SUBMIT", len(ev) == 1 and ev[0].get("action") == "SUBMIT", ev)

    # 另一个学生看不到 → 403
    stu2 = Client()
    stu2.login("20260002", "demo456")
    st, body, _ = stu2.call("GET", "/api/tickets/%s" % tid)
    check("其他学生看此单 → 403", st == 403, (st, body))
    st, body, _ = stu2.call("GET", "/api/tickets")
    check("另一学生列表里没有这张单", not any(x["id"] == tid for x in body["data"]["items"]), st)

    # 管理员可以看
    admin = Client()
    admin.login("admin", "admin123")
    st, body, _ = admin.call("GET", "/api/tickets/%s" % tid)
    check("管理员看此单 → 200", st == 200, st)
    st, body, _ = admin.call("GET", "/api/tickets")
    check("管理员列表能看到全量", st == 200 and any(x["id"] == tid for x in body["data"]["items"]), st)

    # 维修工未派单 → 看不到
    tech = Client()
    tech.login("tech01", "tech123")
    st, body, _ = tech.call("GET", "/api/tickets/%s" % tid)
    check("未派单的维修工看此单 → 403", st == 403, st)

    # 参数校验
    st, body, _ = stu.call("POST", "/api/tickets", {
        "title": "", "description": "x", "categoryId": "1", "location": "x", "building": "图书馆"})
    check("缺标题 → 400", st == 400, (st, body))
    st, body, _ = stu.call("POST", "/api/tickets", {
        "title": "x", "description": "x", "categoryId": "999", "location": "x", "building": "图书馆"})
    check("不存在的分类 → 400", st == 400, (st, body))
    st, body, _ = stu.call("POST", "/api/tickets", {
        "title": "x", "description": "x", "categoryId": "1", "location": "x", "building": "图书馆", "priority": "BAD"})
    check("非法 priority → 400", st == 400, (st, body))
    st, body, _ = admin.call("POST", "/api/tickets", {
        "title": "x", "description": "x", "categoryId": "1", "location": "x", "building": "图书馆"})
    check("管理员提交报修 → 403", st == 403, (st, body))

    # 查询校验 / 分页
    st, body, _ = stu.call("GET", "/api/tickets?status=BAD")
    check("?status=BAD → 400", st == 400, st)
    st, body, _ = stu.call("GET", "/api/tickets?page=1&size=1")
    check("分页 size=1 → items 1 条 + totalPages", st == 200 and len(body["data"]["items"]) == 1 and body["data"]["totalPages"] >= 1, (st, body))
    st, body, _ = stu.call("GET", "/api/tickets/999999")
    check("不存在的工单 → 404", st == 404, st)

    print("\n结果: %d passed, %d failed" % (PASS, FAIL))
    return 0 if FAIL == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
