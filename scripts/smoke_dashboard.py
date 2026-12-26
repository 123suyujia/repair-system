#!/usr/bin/env python3
"""D5 冒烟：看板数字 ↔ 列表数据一致、超时筛选、派单负载、通知中心、7 天高频故障。"""
import http.cookiejar
import json
import sys
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime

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
            with self.opener.open(req, timeout=15) as r:
                raw = r.read().decode("utf-8", "replace")
                return r.status, (json.loads(raw) if raw else None), dict(r.headers)
        except urllib.error.HTTPError as e:
            raw = e.read().decode("utf-8", "replace")
            try:
                body = json.loads(raw) if raw else None
            except Exception:
                body = raw
            return e.code, body, dict(e.headers)

    def login(self, u, p):
        st, b, _ = self.call("POST", "/api/sessions", {"username": u, "password": p})
        assert st == 201, (u, st, b)


def all_tickets(client):
    st, b, _ = client.call("GET", "/api/tickets?size=50")
    assert st == 200, (st, b)
    return b["data"]["items"]


def overview(client):
    st, b, _ = client.call("GET", "/api/stats/overview")
    assert st == 200, (st, b)
    return b["data"]


def unread(client):
    st, b, _ = client.call("GET", "/api/notifications/unread-count")
    assert st == 200, (st, b)
    return b["data"]["count"]


def parse_dt(s):
    return datetime.strptime(s, "%Y-%m-%d %H:%M:%S")


def main():
    print("== D5 看板/超时/通知/高频 冒烟测试:", BASE)
    admin = Client(); admin.login("admin", "admin123")
    stu = Client(); stu.login("20260001", "demo123")
    tech = Client(); tech.login("tech01", "tech123")

    # ---------- 看板与列表一致 ----------
    print("-- 看板数字 ↔ 列表数据")
    ov = overview(admin)
    items = all_tickets(admin)
    check("total == 列表总数", ov["total"] == len(items) and ov["total"] > 0, (ov["total"], len(items)))
    by = {s: sum(1 for x in items if x["status"] == s) for s in
          ["PENDING", "ASSIGNED", "IN_PROGRESS", "COMPLETED", "CLOSED", "CANCELLED"]}
    check("byStatus 与列表一致", ov["byStatus"] == by, (ov["byStatus"], by))
    od = sum(1 for x in items if x["overdue"])
    check("overdue 与列表一致", ov["overdue"] == od, (ov["overdue"], od))

    comp = [x for x in items if x["completedAt"]]
    check("slaEvaluated == 有 completedAt 的数量", ov["slaEvaluated"] == len(comp), (ov["slaEvaluated"], len(comp)))
    sla_met = sum(1 for x in comp if x["completedAt"] <= x["dueAt"])
    check("slaMet 一致", ov["slaMet"] == sla_met, (ov["slaMet"], sla_met))
    if len(comp):
        mttr = sum((parse_dt(x["completedAt"]) - parse_dt(x["createdAt"])).total_seconds() / 3600 for x in comp) / len(comp)
        check("MTTR 小时 ≈ 列表算出的均值", abs(ov["mttrHours"] - round(mttr, 2)) <= 0.05, (ov["mttrHours"], round(mttr, 2)))
    ratings = [x["rating"] for x in items if x["rating"] is not None]
    check("satisfactionCount 一致", ov["satisfactionCount"] == len(ratings), (ov["satisfactionCount"], len(ratings)))
    if ratings:
        check("满意度均值一致", abs(ov["satisfactionAvg"] - round(sum(ratings) / len(ratings), 2)) <= 0.01,
              (ov["satisfactionAvg"], round(sum(ratings) / len(ratings), 2)))
    cat_sum = sum(c["count"] for c in ov["byCategory"])
    check("分类分布 count 合计 == total", cat_sum == ov["total"], (cat_sum, ov["total"]))
    cat_api = {c["name"]: c["count"] for c in ov["byCategory"]}
    cat_list = {}
    for x in items:
        cat_list[x["categoryName"]] = cat_list.get(x["categoryName"], 0) + 1
    check("分类分布与列表一致", cat_api == cat_list, (cat_api, cat_list))
    check("scope=ADMIN", ov["scope"] == "ADMIN", ov["scope"])

    # 角色范围
    for c, scope in [(stu, "STUDENT"), (tech, "TECHNICIAN")]:
        o = overview(c)
        ts = c.call("GET", "/api/tickets?size=50")[1]["data"]["items"]
        check(scope + " 看板 scope & total 对得上自己列表", o["scope"] == scope and o["total"] == len(ts), (o["scope"], o["total"], len(ts)))

    # ---------- 超时筛选 ----------
    print("-- 超时筛选")
    st, b, _ = admin.call("GET", "/api/tickets?overdue=true&size=50")
    check("overdue=true 全部 overdue 且数量一致", st == 200 and len(b["data"]["items"]) == od
          and all(x["overdue"] for x in b["data"]["items"]), (st, len(b.get("data", {}).get("items", []))))
    st, b, _ = admin.call("GET", "/api/tickets?overdue=false&size=50")
    check("overdue=false 数量 = total - overdue",
          st == 200 and len(b["data"]["items"]) == len(items) - od, st)
    st, b, _ = admin.call("GET", "/api/tickets?overdue=yes")
    check("overdue=yes → 400", st == 400, st)

    # ---------- 派单负载 ----------
    print("-- 维修工负载")
    st, b, _ = admin.call("GET", "/api/users/technicians")
    techs = b.get("data", []) if isinstance(b, dict) else []
    check("管理员 GET /api/users/technicians → 200", st == 200 and len(techs) >= 2, (st, techs))
    for t in techs:
        expect = sum(1 for x in items if x["assigneeId"] == t["id"] and x["status"] in ("ASSIGNED", "IN_PROGRESS"))
        check("activeCount 对得上 %s" % t["displayName"], t["activeCount"] == expect, (t["activeCount"], expect))
    st, b, _ = stu.call("GET", "/api/users/technicians")
    check("学生看 technicians → 403", st == 403, st)

    # ---------- 通知中心 ----------
    print("-- 通知中心")
    u_admin0, u_stu0, u_tech0 = unread(admin), unread(stu), unread(tech)
    st, b, _ = stu.call("POST", "/api/tickets", {
        "title": "D5测试：通知流程", "description": "测试通知用", "categoryId": "1",
        "location": "D5测试地点", "building": "其他", "priority": "NORMAL"})
    assert st == 201, (st, b)
    tid = b["data"]["id"]
    check("提交报修 → 管理员未读 +1", unread(admin) == u_admin0 + 1, (u_admin0, unread(admin)))

    st, b, _ = admin.call("GET", "/api/notifications?unread=true&size=50")
    check("管理员未读列表有 SUBMITTED 通知",
          st == 200 and any(n["type"] == "SUBMITTED" and n["ticketId"] == tid for n in b["data"]["items"]),
          b.get("data", {}).get("items", [])[:2])
    check("通知列表 unread 字段 == unread-count", b["data"]["unread"] == unread(admin), b["data"].get("unread"))

    admin.call("POST", "/api/tickets/%s/transitions" % tid, {"action": "ASSIGN", "assigneeId": "2"})
    check("派单 → 维修工未读 +1", unread(tech) == u_tech0 + 1, (u_tech0, unread(tech)))
    check("派单 → 报修人未读 +1", unread(stu) == u_stu0 + 1, (u_stu0, unread(stu)))
    tech.call("POST", "/api/tickets/%s/transitions" % tid, {"action": "ACCEPT"})
    check("接单 → 报修人未读再 +1", unread(stu) == u_stu0 + 2, (u_stu0, unread(stu)))
    tech.call("POST", "/api/tickets/%s/transitions" % tid, {"action": "COMPLETE", "note": "D5 测试完工"})
    check("完工 → 报修人未读再 +1", unread(stu) == u_stu0 + 3, (u_stu0, unread(stu)))
    stu.call("POST", "/api/tickets/%s/transitions" % tid, {"action": "CONFIRM", "rating": "5"})
    check("确认 → 维修工未读再 +1", unread(tech) == u_tech0 + 2, (u_tech0, unread(tech)))

    # 未读列表全是未读
    st, b, _ = stu.call("GET", "/api/notifications?unread=true&size=50")
    items_n = b["data"]["items"]
    check("未读列表全部 read=false", all(not n["read"] for n in items_n) and len(items_n) == unread(stu), st)
    check("通知内容含单号", any("D5测试" in (n.get("ticketTitle") or "") for n in items_n), items_n[:1])

    nid = items_n[0]["id"]
    st, b, _ = stu.call("POST", "/api/notifications/%s/read" % nid)
    check("标记一条已读 → 200", st == 200, (st, b))
    check("未读数 -1", unread(stu) == u_stu0 + 2, unread(stu))
    st, b, _ = stu.call("GET", "/api/notifications?size=50")
    got = [n for n in b["data"]["items"] if n["id"] == nid][0]
    check("该条 read=true", got["read"] is True, got)

    # 别人的通知：tech 拿 stu 的通知 id 去标 → 404
    st, b, _ = tech.call("POST", "/api/notifications/%s/read" % nid)
    check("标记别人的通知 → 404", st == 404, st)

    st, b, _ = stu.call("POST", "/api/notifications/read-all")
    check("read-all → 200 且 unread=0", st == 200 and unread(stu) == 0, (st, b, unread(stu)))
    st, b, _ = stu.call("GET", "/api/notifications?unread=true")
    check("全部已读后 unread 列表为空", st == 200 and b["data"]["items"] == [], st)
    st, b, _ = stu.call("GET", "/api/notifications")
    check("全部通知仍可查（总量>0）", st == 200 and b["data"]["total"] > 0, st)
    st, b, _ = Client().call("GET", "/api/notifications/unread-count")
    check("未登录看通知 → 401", st == 401, st)

    # ---------- 高频故障：同地点+同分类 7 天内 >=3 ----------
    print("-- 7 天高频故障")
    loc = "D5测试高频点"
    for i in range(3):
        st, b, _ = stu.call("POST", "/api/tickets", {
            "title": "D5测试：高频%d" % i, "description": "高频测试", "categoryId": "1",
            "location": loc, "building": "其他", "priority": "NORMAL"})
        assert st == 201, (st, b)
    ov2 = overview(admin)
    hit = [h for h in ov2["highFrequency"] if h["location"] == loc and h["categoryId"] == 1]
    check("高频故障出现（同地点+同分类 3 单）", len(hit) == 1 and hit[0]["count"] >= 3, ov2["highFrequency"])

    # ---------- 我（学生）看板 scope: 高频只统计自己的 ----------
    ov_s = overview(stu)
    check("学生看板 highFrequency 也是自己的（该地点 3 条）",
          any(h["location"] == loc for h in ov_s["highFrequency"]), ov_s["highFrequency"])

    print("\n结果: %d passed, %d failed" % (PASS, FAIL))
    return 0 if FAIL == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
