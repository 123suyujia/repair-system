#!/usr/bin/env python3
"""v1.2.0 冒烟：资产台账 / 二维码报修 / 宿管楼栋隔离 / 历史工单可见性。"""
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
            with self.opener.open(req, timeout=20) as r:
                raw = r.read()
                try:
                    body = json.loads(raw) if raw[:1] in (b"{", b"[") else None
                except Exception:
                    body = None
                return r.status, body, raw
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
    print("== v1.2.0 资产台账 + 二维码报修 冒烟测试:", BASE)
    admin = Client(); admin.login("admin", "admin123")
    stu = Client(); stu.login("20260001", "demo123")
    d1 = Client(); d1.login("dorm01", "dorm123")

    # ---- assets list ----
    st, b, _ = stu.call("GET", "/api/assets?size=50")
    total0 = b["data"]["total"] if st == 200 else -1
    items = b["data"]["items"] if st == 200 else []
    check("GET /api/assets → 200，总资产 >= 10", st == 200 and total0 >= 10, (st, total0))
    first = items[0] if items else {}
    check("资产字段齐全 (code/name/building/categoryName/status/openTicketCount)",
          all(k in first for k in ["code", "name", "building", "categoryName", "status", "openTicketCount"]), list(first)[:8])
    check("含 AS-0001", any(x["code"] == "AS-0001" for x in items), [x["code"] for x in items][:3])
    st, b, _ = stu.call("GET", "/api/assets?keyword=AS-0001")
    check("?keyword=AS-0001 → 1 条", st == 200 and b["data"]["total"] == 1, b and b.get("data", {}).get("total"))
    st, b, _ = stu.call("GET", "/api/assets?building=" + urllib.parse.quote("3号宿舍楼"))
    check("?building=3号宿舍楼 → 都属该楼", st == 200 and all(x["building"] == "3号宿舍楼" for x in b["data"]["items"]) and b["data"]["total"] >= 1, st)
    st, b, _ = stu.call("GET", "/api/assets?status=BOGUS")
    check("?status=BOGUS → 400", st == 400, st)

    # ---- detail + history visibility ----
    st, b, _ = stu.call("GET", "/api/assets/1")
    d = b["data"] if st == 200 else {}
    check("学生看资产 1 详情 → 200（含 tickets）", st == 200 and d.get("code") == "AS-0001" and "tickets" in d, st)
    check("学生只看到自己的历史工单（reporterId=4）", all(t["reporterId"] == 4 for t in d.get("tickets", [])), d.get("tickets", [])[:1])
    st, b, _ = stu.call("GET", "/api/assets/2")
    check("别人的资产 2：学生 tickets 为空（不泄露）", st == 200 and b["data"]["tickets"] == [], b and b.get("data", {}).get("tickets"))
    st, b, _ = admin.call("GET", "/api/assets/2")
    check("admin 看资产 2 有历史工单", st == 200 and len(b["data"]["tickets"]) >= 1, st)

    # ---- 宿管按楼栋 ----
    st, b, _ = d1.call("GET", "/api/assets?size=50")
    check("宿管 GET /api/assets → 只返回 3号宿舍楼", st == 200 and all(x["building"] == "3号宿舍楼" for x in b["data"]["items"]) and b["data"]["total"] >= 1, st)
    st, b, _ = d1.call("GET", "/api/assets?building=" + urllib.parse.quote("图书馆"))
    check("宿管即使传 building=图书馆 仍被强制本楼栋", st == 200 and all(x["building"] == "3号宿舍楼" for x in b["data"]["items"]), st)
    check("宿管看本楼栋资产详情 → 200", d1.call("GET", "/api/assets/3")[0] == 200, "")
    check("宿管看别楼栋资产 → 403", d1.call("GET", "/api/assets/1")[0] == 403, "")
    check("未登录 GET /api/assets → 401", Client().call("GET", "/api/assets")[0] == 401, "")

    # ---- admin create / update ----
    check("学生 POST /api/assets → 403", stu.call("POST", "/api/assets", {"code": "HACK-1", "name": "x"})[0] == 403, "")
    st, b, _ = admin.call("POST", "/api/assets", {
        "code": "TEST-9001", "name": "测试资产 4F 空调", "categoryId": "3",
        "building": "图书馆", "location": "图书馆 4F 测试点", "note": "测试用", "status": "NORMAL"})
    check("管理员新增资产 → 201", st == 201 and b["data"]["code"] == "TEST-9001", (st, b and b.get("data", {}).get("code")))
    aid = b["data"]["id"] if st == 201 else None
    st, b, _ = admin.call("POST", "/api/assets", {
        "code": "TEST-9001", "name": "重复", "categoryId": "3",
        "building": "图书馆", "location": "x"})
    check("重复资产码 → 400", st == 400, st)
    st, b, _ = admin.call("POST", "/api/assets", {
        "code": "TEST-9002", "name": "x", "categoryId": "3", "building": "火星", "location": "x"})
    check("非法楼栋 → 400", st == 400, st)
    st, b, _ = admin.call("POST", "/api/assets", {
        "code": "TEST-9003", "name": "x", "categoryId": "999", "building": "图书馆", "location": "x"})
    check("不存在分类 → 400", st == 400, st)

    st, b, _ = admin.call("POST", "/api/assets/%s" % aid, {
        "name": "测试资产 4F 空调（改名）", "categoryId": "3", "building": "图书馆",
        "location": "图书馆 4F 测试点", "note": "已改", "status": "RETIRED"})
    check("管理员修改资产 → 200 且 status=RETIRED", st == 200 and b["data"]["status"] == "RETIRED", st)
    check("修改不存在的资产 → 404", admin.call("POST", "/api/assets/99999", {"name": "x", "categoryId": "1", "building": "图书馆", "location": "x"})[0] == 404, "")
    check("GET 不存在的资产 → 404", admin.call("GET", "/api/assets/99999")[0] == 404, "")

    # ---- 选资产报修：资产覆盖 楼栋/分类/地点 ----
    st, b, _ = stu.call("POST", "/api/tickets", {
        "title": "v1.2资产测试：选设备报修", "description": "选设备自动带出",
        "categoryId": "1", "location": "手动地点", "building": "教学楼A",
        "assetId": str(aid if False else 1), "priority": "NORMAL"})
    check("选资产报修 → 201", st == 201, (st, b and str(b)[:150]))
    if st == 201:
        t = b["data"]
        check("返回带 assetId/assetCode/assetName", t["assetId"] == 1 and t["assetCode"] == "AS-0001" and bool(t["assetName"]), (t.get("assetId"), t.get("assetCode")))
        check("资产覆盖：building=图书馆 / location=资产位置 / category=水电维修",
              t["building"] == "图书馆" and t["location"] == "图书馆 2F 东侧卫生间" and t["categoryName"] == "水电维修",
              (t["building"], t["location"], t["categoryName"]))
        new_id = t["id"]

    st, b, _ = stu.call("GET", "/api/assets/1")
    check("资产 1 的历史工单含新单", any(x["id"] == new_id for x in b["data"].get("tickets", [])), "")
    check("停用资产不能报修 → 400", stu.call("POST", "/api/tickets", {
        "title": "x", "description": "x", "categoryId": "1", "location": "x", "building": "图书馆",
        "assetId": str(aid)})[0] == 400, "")
    check("不存在的 assetId → 400", stu.call("POST", "/api/tickets", {
        "title": "x", "description": "x", "categoryId": "1", "location": "x", "building": "图书馆",
        "assetId": "99999"})[0] == 400, "")

    print("\n结果: %d passed, %d failed" % (PASS, FAIL))
    return 0 if FAIL == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
