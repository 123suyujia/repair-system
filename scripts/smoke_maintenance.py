#!/usr/bin/env python3
"""v1.2.2 冒烟：预防性维护（列表/filter/summary/新增/标记完成）+ 看板 topLocations/monthlyTrend。"""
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


def main():
    print("== v1.2.2 预防性维护 + 报表增强 冒烟测试:", BASE)
    admin = Client(); admin.login("admin", "admin123")
    stu = Client(); stu.login("20260001", "demo123")
    dorm = Client(); dorm.login("dorm01", "dorm123")

    # ---- list / filter / summary ----
    st, b, _ = admin.call("GET", "/api/maintenance-plans?size=100")
    allp = b["data"]["items"] if st == 200 else []
    check("admin GET /api/maintenance-plans → 200（>=5）", st == 200 and b["data"]["total"] >= 5, (st, b and b.get("data", {}).get("total")))
    check("计划字段齐全 (assetCode/assetName/title/cycleDays/nextDueAt/dueState)",
          all(k in allp[0] for k in ["id", "assetId", "assetCode", "assetName", "title", "cycleDays", "nextDueAt", "dueState"]), list(allp[0])[:10] if allp else None)

    st, b, _ = admin.call("GET", "/api/maintenance-plans?filter=overdue&size=100")
    od_count = b["data"]["total"]
    check("filter=overdue 全是 OVERDUE", st == 200 and od_count >= 1 and all(x["dueState"] == "OVERDUE" for x in b["data"]["items"]), (st, od_count))
    st, b, _ = admin.call("GET", "/api/maintenance-plans?filter=soon&size=100")
    soon_count = b["data"]["total"]
    check("filter=soon 全是 DUE_SOON 且 >=1", st == 200 and soon_count >= 1 and all(x["dueState"] == "DUE_SOON" for x in b["data"]["items"]), (st, soon_count))
    st, b, _ = admin.call("GET", "/api/maintenance-plans/summary")
    sm = b["data"] if st == 200 else {}
    check("summary overdue/dueSoon 与 filter total 一致", st == 200 and sm.get("overdue") == od_count and sm.get("dueSoon") == soon_count, (sm, od_count, soon_count))
    check("summary total == 全量 list total", sm.get("total") == len(allp), (sm.get("total"), len(allp)))

    check("学生看保养计划 → 403", stu.call("GET", "/api/maintenance-plans")[0] == 403, "")
    check("宿管看保养计划 → 403", dorm.call("GET", "/api/maintenance-plans")[0] == 403, "")
    check("未登录 → 401", Client().call("GET", "/api/maintenance-plans")[0] == 401, "")
    check("非法 filter → 400", admin.call("GET", "/api/maintenance-plans?filter=bad")[0] == 400, "")

    # ---- 新增 ----
    st, b, _ = admin.call("POST", "/api/maintenance-plans", {
        "assetId": "1", "title": "v1.2.2测试：洗手池巡检", "cycleDays": "30"})
    check("admin 新增保养计划 → 201", st == 201 and b["data"]["cycleDays"] == 30, (st, b and str(b)[:120]))
    pid = b["data"]["id"] if st == 201 else None
    check("新计划 nextDueAt 有值、dueState=OK", st == 201 and b["data"]["nextDueAt"] and b["data"]["dueState"] == "OK",
          b.get("data", {}).get("dueState") if st == 201 else None)
    check("cycleDays=0 → 400", admin.call("POST", "/api/maintenance-plans", {"assetId": "1", "title": "x", "cycleDays": "0"})[0] == 400, "")
    check("cycleDays=4000 → 400", admin.call("POST", "/api/maintenance-plans", {"assetId": "1", "title": "x", "cycleDays": "4000"})[0] == 400, "")
    check("空标题 → 400", admin.call("POST", "/api/maintenance-plans", {"assetId": "1", "title": "", "cycleDays": "30"})[0] == 400, "")
    check("不存在的资产 → 400", admin.call("POST", "/api/maintenance-plans", {"assetId": "99999", "title": "x", "cycleDays": "30"})[0] == 400, "")
    check("学生新增保养计划 → 403", stu.call("POST", "/api/maintenance-plans", {"assetId": "1", "title": "x", "cycleDays": "30"})[0] == 403, "")

    # ---- 标记完成 ----
    st, b, _ = admin.call("POST", "/api/maintenance-plans/%s/done" % pid, {})
    check("标记完成 → 200，lastDoneAt 有值、dueState=OK", st == 200 and b["data"].get("lastDoneAt") and b["data"]["dueState"] == "OK", st)
    st, b, _ = admin.call("GET", "/api/maintenance-plans/summary")
    check("新增后再 summary total +1", b["data"]["total"] >= 6, b["data"].get("total"))
    check("不存在计划标记完成 → 404", admin.call("POST", "/api/maintenance-plans/99999/done", {})[0] == 404, "")
    check("学生标记完成 → 403", stu.call("POST", "/api/maintenance-plans/%s/done" % pid, {})[0] == 403, "")

    # 把一个原本逾期的计划标记完成 → 逾期数 -1
    st, b, _ = admin.call("GET", "/api/maintenance-plans?filter=overdue&size=100")
    if b["data"]["items"]:
        before_od = b["data"]["total"]
        odid = b["data"]["items"][0]["id"]
        admin.call("POST", "/api/maintenance-plans/%s/done" % odid, {})
        st, b2, _ = admin.call("GET", "/api/maintenance-plans/summary")
        check("逾期计划标记完成后 overdue -1", b2["data"]["overdue"] == before_od - 1, (before_od, b2["data"].get("overdue")))

    # ---- 看板报表新增字段 ----
    st, b, _ = admin.call("GET", "/api/stats/overview")
    ov = b["data"] if st == 200 else {}
    check("overview 有 topLocations（<=5）", isinstance(ov.get("topLocations"), list) and 1 <= len(ov["topLocations"]) <= 5, ov.get("topLocations"))
    check("topLocations 按 count 降序", all(ov["topLocations"][i]["count"] >= ov["topLocations"][i + 1]["count"] for i in range(len(ov["topLocations"]) - 1)), "")
    check("overview 有 monthlyTrend 6 个月", isinstance(ov.get("monthlyTrend"), list) and len(ov["monthlyTrend"]) == 6, ov.get("monthlyTrend"))
    check("monthlyTrend 最后一个月是当前月", ov["monthlyTrend"][-1]["month"] == datetime.now().strftime("%Y-%m"), ov["monthlyTrend"][-1] if ov.get("monthlyTrend") else None)
    st, b, _ = stu.call("GET", "/api/stats/overview")
    check("学生看板也有 6 个月 trend（按学生范围）", st == 200 and len(b["data"]["monthlyTrend"]) == 6, st)

    print("\n结果: %d passed, %d failed" % (PASS, FAIL))
    return 0 if FAIL == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
