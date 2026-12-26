#!/usr/bin/env python3
"""v1.2.1 冒烟：预约上门时段（preferredAt） + 催办（POST /api/tickets/{id}/urge）。"""
import http.cookiejar
import json
import sys
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timedelta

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
            with self.opener.open(req, timeout=20) as r:
                raw = r.read()
                return r.status, (json.loads(raw) if raw[:1] == b"{" else None), raw
        except urllib.error.HTTPError as e:
            raw = e.read()
            try:
                body = json.loads(raw) if raw[:1] == b"{" else None
            except Exception:
                body = None
            return e.code, body, raw

    def login(self, u, p):
        st, b, _ = self.call("POST", "/api/sessions", {"username": u, "password": p})
        assert st == 201, (u, st)


def make_ticket(cli, title, preferred=None):
    f = {"title": title, "description": "v1.2.1 预约/催办测试", "categoryId": "1",
         "location": "v1.2.1测试点", "building": "其他", "priority": "NORMAL"}
    if preferred is not None:
        f["preferredAt"] = preferred
    return cli.call("POST", "/api/tickets", f)


def unread(cli):
    return cli.call("GET", "/api/notifications/unread-count")[1]["data"]["count"]


def main():
    print("== v1.2.1 预约上门 + 催办 冒烟测试:", BASE)
    stu = Client(); stu.login("20260001", "demo123")
    stu2 = Client(); stu2.login("20260002", "demo456")
    admin = Client(); admin.login("admin", "admin123")
    tech = Client(); tech.login("tech01", "tech123")

    # ---------- 预约上门时间 ----------
    st, b, _ = make_ticket(stu, "v1.2.1测试：无预约")
    check("不带 preferredAt → 201，preferredAt=null", st == 201 and b["data"].get("preferredAt") is None, st)

    tomorrow = (datetime.now() + timedelta(days=1)).replace(hour=9, minute=30, second=0, microsecond=0)
    pref_in = tomorrow.strftime("%Y-%m-%dT%H:%M")
    pref_out = tomorrow.strftime("%Y-%m-%d %H:%M:%S")
    st, b, _ = make_ticket(stu, "v1.2.1测试：有预约", pref_in)
    check("带 preferredAt（datetime-local）→ 201", st == 201, (st, b and str(b)[:120]))
    check("preferredAt 回显正确", st == 201 and b["data"].get("preferredAt") == pref_out,
          (b.get("data", {}).get("preferredAt"), pref_out))
    tid = b["data"]["id"] if st == 201 else None
    st, b, _ = stu.call("GET", "/api/tickets/%s" % tid)
    check("详情有 preferredAt", st == 200 and b["data"].get("preferredAt") == pref_out, st)
    st, b, _ = stu.call("GET", "/api/tickets?keyword=" + urllib.parse.quote("v1.2.1测试：有预约"))
    check("列表项也带 preferredAt", st == 200 and b["data"]["items"] and b["data"]["items"][0].get("preferredAt") == pref_out, st)

    past = (datetime.now() - timedelta(days=1)).strftime("%Y-%m-%dT%H:%M")
    check("过去的预约时间 → 400", make_ticket(stu, "过去时间测试", past)[0] == 400, "")
    far = (datetime.now() + timedelta(days=61)).strftime("%Y-%m-%dT%H:%M")
    check("超过 60 天的预约 → 400", make_ticket(stu, "太远时间测试", far)[0] == 400, "")
    check("乱写的时间格式 → 400", make_ticket(stu, "坏格式测试", "not-a-date")[0] == 400, "")

    # ---------- 催办 ----------
    st, b, _ = make_ticket(stu, "v1.2.1测试：催办用")
    assert st == 201, (st, b)
    tid = b["data"]["id"]
    version0 = b["data"]["version"]

    check("未登录催办 → 401", Client().call("POST", "/api/tickets/%s/urge" % tid)[0] == 401, "")
    check("别的学生催办 → 403", stu2.call("POST", "/api/tickets/%s/urge" % tid)[0] == 403, "")
    check("管理员催办 → 403", admin.call("POST", "/api/tickets/%s/urge" % tid)[0] == 403, "")
    check("维修工催办 → 403", tech.call("POST", "/api/tickets/%s/urge" % tid)[0] == 403, "")
    check("不存在的单催办 → 404", stu.call("POST", "/api/tickets/999999/urge")[0] == 404, "")

    before = unread(admin)
    st, b, _ = stu.call("POST", "/api/tickets/%s/urge" % tid, {"note": "麻烦尽快来看一下"})
    check("报修人催办 → 200", st == 200, (st, b and str(b)[:150]))
    ev = b["data"]["events"][-1] if st == 200 else {}
    check("新增一条 URGE 事件（from=to=PENDING）且带 note",
          ev.get("action") == "URGE" and ev.get("fromStatus") == "PENDING" and ev.get("toStatus") == "PENDING"
          and ev.get("note") == "麻烦尽快来看一下", ev)
    check("催办不改状态，version 不变", b["data"]["status"] == "PENDING" and b["data"]["version"] == version0,
          (b["data"].get("status"), b["data"].get("version")))
    check("管理员未读数 +1", unread(admin) == before + 1, (before, unread(admin)))
    st, b, _ = admin.call("GET", "/api/notifications?unread=true&size=50")
    check("管理员收到 URGED 通知（内容含催办）",
          st == 200 and any(x["type"] == "URGED" and x["ticketId"] == tid and "催办" in x["content"] for x in b["data"]["items"]),
          [x["type"] for x in b.get("data", {}).get("items", [])][:3])

    st, b, _ = stu.call("POST", "/api/tickets/%s/urge" % tid)
    check("24h 内再次催办 → 429 TOO_MANY_REQUESTS", st == 429 and b.get("code") == "TOO_MANY_REQUESTS", (st, b))
    check("已关闭的工单不能催办 → 409 INVALID_STATE", stu.call("POST", "/api/tickets/9/urge")[0] == 409, "")
    check("已取消的工单不能催办 → 409", stu2.call("POST", "/api/tickets/10/urge")[0] == 409, "")

    print("\n结果: %d passed, %d failed" % (PASS, FAIL))
    return 0 if FAIL == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
