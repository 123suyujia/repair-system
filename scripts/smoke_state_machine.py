#!/usr/bin/env python3
"""D4 状态机接口冒烟：主流程 / 驳回返工 / 撤单 / 改派 / 并发接单。"""
import http.cookiejar
import json
import sys
import threading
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
        st, body, _ = self.call("POST", "/api/sessions", {"username": u, "password": p})
        assert st == 201, (u, st, body)


def create(client, title, location="D4测试地点"):
    st, body, _ = client.call("POST", "/api/tickets", {
        "title": title, "description": "D4 状态机测试用单",
        "categoryId": "1", "location": location, "building": "图书馆", "priority": "NORMAL"})
    assert st == 201, (st, body)
    return body["data"]


def act(client, tid, action, **fields):
    form = {"action": action}
    form.update({k: str(v) for k, v in fields.items() if v is not None})
    return client.call("POST", "/api/tickets/%s/transitions" % tid, form)


def main():
    print("== D4 状态机接口冒烟测试:", BASE)
    stu = Client(); stu.login("20260001", "demo123")
    stu2 = Client(); stu2.login("20260002", "demo456")
    admin = Client(); admin.login("admin", "admin123")
    t1 = Client(); t1.login("tech01", "tech123")
    t2 = Client(); t2.login("tech02", "tech123")

    # ---------- A. 主流程 ----------
    print("-- 主流程：提交 → 派单 → 接单 → 完工 → 确认")
    tk = create(stu, "D4测试：状态机主流程")
    tid = tk["id"]
    st, b, _ = stu.call("GET", "/api/tickets/%s" % tid)
    check("新单学生 allowedActions=[CANCEL]", st == 200 and b["data"]["allowedActions"] == ["CANCEL"], b.get("data", {}).get("allowedActions"))

    st, b, _ = Client().call("POST", "/api/tickets/%s/transitions" % tid, {"action": "ASSIGN", "assigneeId": "2"})
    check("未登录流转 → 401", st == 401, st)
    st, b, _ = act(stu, tid, "ASSIGN", assigneeId=2)
    check("学生 ASSIGN → 403", st == 403, (st, b))
    st, b, _ = act(admin, tid, "ASSIGN")
    check("管理员 ASSIGN 无 assigneeId → 400", st == 400, (st, b))
    st, b, _ = act(admin, tid, "ASSIGN", assigneeId=999)
    check("ASSIGN 不存在的人 → 400", st == 400, (st, b))
    st, b, _ = act(admin, tid, "ASSIGN", assigneeId=4)
    check("ASSIGN 给非维修工 → 400", st == 400, (st, b))
    st, b, _ = act(admin, tid, "ASSIGN", assigneeId=2)
    check("管理员 ASSIGN → 200 / ASSIGNED / 王师傅", st == 200 and b["data"]["status"] == "ASSIGNED" and b["data"]["assigneeName"] == "王师傅", (st, b.get("data", {}).get("status") if b else b))
    check("派单后 version=1", b["data"]["version"] == 1, b["data"]["version"])
    check("管理员 ASSIGNED 时可 REASSIGN", b["data"]["allowedActions"] == ["REASSIGN"], b["data"]["allowedActions"])

    st, b, _ = act(t2, tid, "ACCEPT")
    check("非被派维修工 ACCEPT → 403", st == 403, (st, b))
    st, b, _ = act(t1, tid, "ACCEPT")
    check("被派维修工 ACCEPT → 200 / IN_PROGRESS", st == 200 and b["data"]["status"] == "IN_PROGRESS", st)
    check("ACCEPT 写入 acceptedAt", bool(b["data"]["acceptedAt"]), b["data"]["acceptedAt"])
    st, b, _ = act(t1, tid, "ACCEPT")
    check("重复 ACCEPT → 409 INVALID_TRANSITION", st == 409 and b["code"] == "INVALID_TRANSITION", (st, b))
    st, b, _ = act(t1, tid, "COMPLETE")
    check("COMPLETE 不写说明 → 400", st == 400, (st, b))
    st, b, _ = act(t1, tid, "COMPLETE", note="已更换水龙头阀芯")
    check("COMPLETE → 200 / COMPLETED", st == 200 and b["data"]["status"] == "COMPLETED" and b["data"]["completionNote"] == "已更换水龙头阀芯", st)
    check("COMPLETED 写 completedAt", bool(b["data"]["completedAt"]), b["data"]["completedAt"])
    st, b, _ = act(admin, tid, "CONFIRM")
    check("管理员 CONFIRM → 403", st == 403, st)
    st, b, _ = act(stu2, tid, "CONFIRM")
    check("别的学生 CONFIRM → 403", st == 403, st)
    st, b, _ = act(stu, tid, "CONFIRM", rating=6)
    check("rating=6 → 400", st == 400, st)
    st, b, _ = act(stu, tid, "CONFIRM", rating=5, ratingComment="修得很快")
    check("报修人 CONFIRM → 200 / CLOSED / rating 5", st == 200 and b["data"]["status"] == "CLOSED" and b["data"]["rating"] == 5, st)
    check("CLOSED 写 closedAt", bool(b["data"]["closedAt"]), b["data"]["closedAt"])
    check("CLOSED 后 allowedActions 为空", b["data"]["allowedActions"] == [], b["data"]["allowedActions"])
    acts = [e["action"] for e in b["data"]["events"]]
    check("时间线 = SUBMIT,ASSIGN,ACCEPT,COMPLETE,CONFIRM",
          acts == ["SUBMIT", "ASSIGN", "ACCEPT", "COMPLETE", "CONFIRM"], acts)
    st, b, _ = act(stu, tid, "CONFIRM", rating=5)
    check("已关闭再 CONFIRM → 409", st == 409, st)
    st, b, _ = act(admin, tid, "FOO")
    check("非法 action → 400", st == 400, st)
    st, b, _ = act(admin, tid, "SUBMIT")
    check("action=SUBMIT → 400", st == 400, st)
    st, b, _ = admin.call("POST", "/api/tickets/999999/transitions", {"action": "ACCEPT"})
    check("不存在工单流转 → 404", st == 404, st)

    # ---------- B. 驳回返工 ----------
    print("-- 驳回返工")
    tk = create(stu, "D4测试：驳回返工")
    tid = tk["id"]
    act(admin, tid, "ASSIGN", assigneeId=2)
    act(t1, tid, "ACCEPT")
    act(t1, tid, "COMPLETE", note="第一次维修")
    st, b, _ = act(stu, tid, "REJECT")
    check("REJECT 不写原因 → 400", st == 400, st)
    st, b, _ = act(stu, tid, "REJECT", note="还是漏水，请复查")
    check("REJECT → 200 / IN_PROGRESS", st == 200 and b["data"]["status"] == "IN_PROGRESS", st)
    check("REJECT 清空 completedAt / completionNote", b["data"]["completedAt"] is None and b["data"]["completionNote"] is None,
          (b["data"]["completedAt"], b["data"]["completionNote"]))
    st2, b2, _ = t1.call("GET", "/api/tickets/%s" % tid)
    check("返工后维修工 allowedActions=[COMPLETE]",
          st2 == 200 and b2["data"]["allowedActions"] == ["COMPLETE"], b2["data"]["allowedActions"])
    st, b, _ = act(t1, tid, "COMPLETE", note="重新紧固")
    check("返工后 COMPLETE → 200", st == 200, st)
    st, b, _ = act(stu, tid, "CONFIRM")
    check("CONFIRM 不评分也 OK → CLOSED", st == 200 and b["data"]["status"] == "CLOSED" and b["data"]["rating"] is None, st)
    check("时间线里有 REJECT", "REJECT" in [e["action"] for e in b["data"]["events"]], [e["action"] for e in b["data"]["events"]])

    # ---------- C. 撤单 ----------
    print("-- 撤单")
    tk = create(stu, "D4测试：撤单")
    tid = tk["id"]
    st, b, _ = act(stu2, tid, "CANCEL")
    check("别人撤我的单 → 403", st == 403, st)
    st, b, _ = act(stu, tid, "CANCEL")
    check("报修人 PENDING CANCEL → 200 / CANCELLED", st == 200 and b["data"]["status"] == "CANCELLED", st)
    st, b, _ = act(admin, tid, "ASSIGN", assigneeId=2)
    check("已取消再 ASSIGN → 409", st == 409, st)

    # ---------- D. 改派（从 IN_PROGRESS） ----------
    print("-- 改派")
    tk = create(stu, "D4测试：改派")
    tid = tk["id"]
    act(admin, tid, "ASSIGN", assigneeId=2)
    st, b, _ = act(admin, tid, "REASSIGN", assigneeId=2)
    check("改派给同一个人 → 400", st == 400, st)
    st, b, _ = act(admin, tid, "REASSIGN", assigneeId=3)
    check("ASSIGNED 改派 tech02 → 200 / ASSIGNED", st == 200 and b["data"]["status"] == "ASSIGNED" and b["data"]["assigneeName"] == "李师傅", st)
    st, b, _ = act(t1, tid, "ACCEPT")
    check("被改派走的 tech01 ACCEPT → 403", st == 403, st)
    st, b, _ = act(t2, tid, "ACCEPT")
    check("新维修工 tech02 ACCEPT → 200", st == 200, st)
    st, b, _ = act(admin, tid, "REASSIGN", assigneeId=2)
    check("IN_PROGRESS 改派回 tech01 → 200 / ASSIGNED", st == 200 and b["data"]["status"] == "ASSIGNED" and b["data"]["assigneeName"] == "王师傅", st)
    check("改派清空 acceptedAt（新人重新接单）", b["data"]["acceptedAt"] is None, b["data"]["acceptedAt"])
    st, b, _ = act(t1, tid, "ACCEPT")
    check("tech01 再次 ACCEPT → 200", st == 200, st)

    # ---------- E. 并发接单：两个请求只能成一个 ----------
    print("-- 并发接单")
    tk = create(stu, "D4测试：并发接单")
    tid = tk["id"]
    act(admin, tid, "ASSIGN", assigneeId=2)
    ca = Client(); ca.login("tech01", "tech123")
    cb = Client(); cb.login("tech01", "tech123")
    barrier = threading.Barrier(2)
    results = [None, None]

    def worker(i, client):
        barrier.wait()
        results[i] = client.call("POST", "/api/tickets/%s/transitions" % tid, {"action": "ACCEPT"})[0:2]

    th1 = threading.Thread(target=worker, args=(0, ca)); th2 = threading.Thread(target=worker, args=(1, cb))
    th1.start(); th2.start(); th1.join(); th2.join()
    codes = sorted(r[0] for r in results)
    check("并发接单：一个 200、一个 409", codes == [200, 409], [(r[0], (r[1] or {}).get("code")) for r in results])
    st, b, _ = admin.call("GET", "/api/tickets/%s" % tid)
    check("并发后只写了一条 ACCEPT 事件",
          sum(1 for e in b["data"]["events"] if e["action"] == "ACCEPT") == 1,
          [e["action"] for e in b["data"]["events"]])

    print("\n结果: %d passed, %d failed" % (PASS, FAIL))
    return 0 if FAIL == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
