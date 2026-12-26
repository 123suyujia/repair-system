#!/usr/bin/env python3
"""v1.1.0 冒烟：宿管按楼栋的数据范围 + 管理员操作日志查询。"""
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
                return r.status, (json.loads(raw) if raw[:1] in (b"{", b"[") else None), raw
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
        return b["data"] if b else None


def main():
    print("== v1.1.0 宿管楼栋 + 操作日志 冒烟测试:", BASE)
    admin = Client(); admin.login("admin", "admin123")
    stu = Client(); stu.login("20260001", "demo123")
    d1 = Client(); me1 = d1.login("dorm01", "dorm123")
    d2 = Client(); me2 = d2.login("dorm02", "dorm123")

    # ---- 登录返回 building ----
    check("dorm01 登录：role=DORM_MANAGER, building=3号宿舍楼",
          me1.get("role") == "DORM_MANAGER" and me1.get("building") == "3号宿舍楼", me1)
    check("dorm02 登录：building=5号宿舍楼", me2.get("building") == "5号宿舍楼", me2.get("building"))
    st, b, _ = d1.call("GET", "/api/sessions/current")
    check("current 带 building", st == 200 and b["data"]["building"] == "3号宿舍楼", b and b.get("data"))

    # ---- 列表：只看本楼栋 ----
    st, b, _ = d1.call("GET", "/api/tickets")
    d = b["data"]
    d1_before = d["total"]
    check("dorm01 列表只含 3号宿舍楼", st == 200 and d1_before > 0
          and all(x["building"] == "3号宿舍楼" for x in d["items"]), (st, d.get("total")))
    check("dorm01 能看本楼栋工单详情（id=3）", d1.call("GET", "/api/tickets/3")[0] == 200, "")
    st, b, _ = d1.call("GET", "/api/tickets/3")
    check("宿管详情 allowedActions 为空（只读）", st == 200 and b["data"]["allowedActions"] == [], b and b.get("data", {}).get("allowedActions"))
    st, b, _ = d1.call("GET", "/api/tickets/7")
    check("dorm01 看 5号宿舍楼 的单 → 403", st == 403, st)

    st, b, _ = d2.call("GET", "/api/tickets")
    d2_before = b["data"]["total"]
    check("dorm02 列表只含 5号宿舍楼（含种子 7 号单）", st == 200 and d2_before > 0
          and all(x["building"] == "5号宿舍楼" for x in b["data"]["items"])
          and any(x["id"] == 7 for x in b["data"]["items"]), b["data"]["total"])
    check("dorm02 看 3号宿舍楼 的单 → 403", d2.call("GET", "/api/tickets/3")[0] == 403, "")

    # ---- 宿管看板只算本楼栋 ----
    st, b, _ = d1.call("GET", "/api/stats/overview")
    ov = b["data"]
    check("dorm01 看板 scope=DORM_MANAGER, total == list total", st == 200 and ov["scope"] == "DORM_MANAGER" and ov["total"] == d1_before, (st, ov.get("scope"), ov.get("total")))
    check("dorm01 看板 byStatus 与 list 一致", sum(ov["byStatus"].values()) == d1_before, ov["byStatus"])

    # ---- 宿管不能做管理员/流转/导出 ----
    st, b, _ = d1.call("POST", "/api/tickets/3/transitions", {"action": "REASSIGN", "assigneeId": "2"})
    check("宿管不能流转（REASSIGN → 403）", st == 403, st)
    check("宿管不能看用户列表（403）", d1.call("GET", "/api/users")[0] == 403, "")
    check("宿管不能看维修工负载（403）", d1.call("GET", "/api/users/technicians")[0] == 403, "")
    check("宿管不能导出 CSV（403）", d1.call("GET", "/api/tickets/export")[0] == 403, "")
    check("宿管不能看操作日志（403）", d1.call("GET", "/api/audit-logs")[0] == 403, "")

    # ---- admin 仍然全部 ----
    st, b, _ = admin.call("GET", "/api/tickets?size=50")
    admin_total = b["data"]["total"] if st == 200 else -1
    check("admin 仍看全局（>= dorm01 的 total，含多楼栋）", st == 200 and admin_total >= d1_before
          and len({x["building"] for x in b["data"]["items"]}) >= 2, admin_total)
    st, b, _ = admin.call("GET", "/api/users?role=DORM_MANAGER")
    check("admin 能看 DORM_MANAGER 列表（2 个，带 building）", st == 200 and len(b["data"]) == 2
          and {x["building"] for x in b["data"]} == {"3号宿舍楼", "5号宿舍楼"}, (st, b.get("data")))

    # ---- 楼栋列表 + 新建必须带楼栋 ----
    st, b, _ = stu.call("GET", "/api/buildings")
    check("GET /api/buildings → 200 含 3号宿舍楼", st == 200 and "3号宿舍楼" in b["data"], st)
    check("未登录 /api/buildings → 401", Client().call("GET", "/api/buildings")[0] == 401, "")
    st, b, _ = stu.call("POST", "/api/tickets", {"title": "无楼栋测试", "description": "x", "categoryId": "1", "location": "x"})
    check("新建报修不带 building → 400", st == 400, st)
    st, b, _ = stu.call("POST", "/api/tickets", {"title": "坏楼栋测试", "description": "x", "categoryId": "1", "location": "x", "building": "火星"})
    check("新建报修 building 非法 → 400", st == 400, st)
    st, b, _ = stu.call("POST", "/api/tickets", {"title": "DORM测试：3号楼新单", "description": "x",
                                                 "categoryId": "1", "location": "3号宿舍楼 2F", "building": "3号宿舍楼"})
    check("带 building 的新建 → 201 且 building 正确", st == 201 and b["data"]["building"] == "3号宿舍楼", st)
    new_id = b["data"]["id"] if st == 201 else None
    check("dorm01 列表新增 3号宿舍楼 单（+1）", d1.call("GET", "/api/tickets")[1]["data"]["total"] == d1_before + 1, "")
    check("dorm02 看不到新单（不变）", d2.call("GET", "/api/tickets")[1]["data"]["total"] == d2_before, "")
    check("dorm01 可通过 keyword 搜到（scope 内）", d1.call("GET", "/api/tickets?keyword=" + urllib.parse.quote("3号楼新单"))[1]["data"]["total"] >= 1, "")

    # ---- 操作日志：ADMIN 可查，支持 keyword / 分页 ----
    st, b, _ = admin.call("GET", "/api/audit-logs?size=5")
    ok = st == 200 and isinstance(b["data"]["items"], list) and len(b["data"]["items"]) <= 5
    check("admin GET /api/audit-logs → 200", ok, (st, b and b.get("data", {}).get("total")))
    item = b["data"]["items"][0] if ok and b["data"]["items"] else {}
    check("日志字段齐全（time/ip/method/uri/status/ms/user/ua）",
          all(k in item for k in ["time", "ip", "method", "uri", "status", "ms", "user", "ua"]), list(item)[:10])
    st, b, _ = admin.call("GET", "/api/audit-logs?keyword=" + urllib.parse.quote("/api/buildings"))
    check("keyword 过滤：/api/buildings 有记录", st == 200 and b["data"]["total"] >= 1, (st, b.get("data", {}).get("total")))
    import uuid
    nohit = "nohit-" + uuid.uuid4().hex
    st, b, _ = admin.call("GET", "/api/audit-logs?keyword=" + nohit)
    check("keyword 无匹配 → total 0", st == 200 and b["data"]["total"] == 0, b["data"].get("total"))
    check("学生看 audit-logs → 403", stu.call("GET", "/api/audit-logs")[0] == 403, "")
    check("未登录 audit-logs → 401", Client().call("GET", "/api/audit-logs")[0] == 401, "")
    check("audit-logs page=0 → 400", admin.call("GET", "/api/audit-logs?page=0")[0] == 400, "")

    print("\n结果: %d passed, %d failed" % (PASS, FAIL))
    return 0 if FAIL == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
