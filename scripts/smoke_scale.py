#!/usr/bin/env python3
"""多学生规模验证：临时加 30 个学生账号 → 30 人同时登录并提交 → 全部 201 + 单号唯一。
需要 mysql 命令行 + REPAIR_DB_USER/REPAIR_DB_PASSWORD 环境变量。
跑完请重新执行 db/seed.sql 清掉这些临时账号与测试工单。"""
import http.cookiejar
import json
import os
import subprocess
import sys
import threading
import urllib.parse
import urllib.request

BASE = (sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080/repair-system").rstrip("/")
N = 30


def mysql(sql):
    cmd = ["mysql", "--default-character-set=utf8mb4", "-N", "-B",
           "-u", os.environ["REPAIR_DB_USER"],
           "-p" + os.environ.get("REPAIR_DB_PASSWORD", ""),
           "repair_system", "-e", sql]
    r = subprocess.run(cmd, capture_output=True, text=True)
    if r.returncode != 0:
        raise RuntimeError(r.stderr[:500])
    return r.stdout


def login(user, pw="demo123"):
    jar = http.cookiejar.CookieJar()
    op = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(jar))
    data = urllib.parse.urlencode({"username": user, "password": pw}).encode()
    op.open(urllib.request.Request(BASE + "/api/sessions", data=data, method="POST"), timeout=20).read()
    return op


def main():
    print("== 多学生规模验证: %d 个学生同时提交 ==" % N)
    # 拿 20260001 的散列（密码 demo123），临时造 30 个学生
    h = mysql("SELECT password_hash FROM app_user WHERE username='20260001'").strip()
    vals = []
    for i in range(1, N + 1):
        u = "202601%02d" % i
        vals.append("('%s','%s','规模测试学生%02d','STUDENT',1)" % (u, h, i))
    mysql("INSERT IGNORE INTO app_user (username,password_hash,display_name,role,enabled) VALUES " + ",".join(vals))

    clients = [login("202601%02d" % i) for i in range(1, N + 1)]
    bar = threading.Barrier(N)
    codes = [None] * N
    nos = [None] * N

    def go(i):
        bar.wait()
        data = urllib.parse.urlencode({
            "title": "规模验证：学生%02d 同时提交" % (i + 1),
            "description": "规模验证", "categoryId": "1",
            "location": "规模验证地点", "building": "其他", "priority": "NORMAL"}).encode()
        try:
            r = clients[i].open(urllib.request.Request(BASE + "/api/tickets", data=data, method="POST"), timeout=40)
            body = json.loads(r.read())
            codes[i] = r.status
            nos[i] = body["data"]["ticketNo"]
        except Exception as e:
            codes[i] = getattr(e, "code", 0)

    ts = [threading.Thread(target=go, args=(i,)) for i in range(N)]
    for t in ts: t.start()
    for t in ts: t.join()

    ok = sum(1 for c in codes if c == 201)
    uniq = len(set(x for x in nos if x))
    print("  submitted: %d/%d → 201" % (ok, N))
    print("  unique ticketNo: %d/%d" % (uniq, ok))
    print("  sample ticketNo:", [x for x in nos if x][:3])

    adm = login("admin", "admin123")
    users = json.loads(adm.open(BASE + "/api/users?role=STUDENT").read())["data"]
    print("  STUDENT accounts now:", len(users))

    passed = (ok == N and uniq == N and len(users) >= N)
    print("结果:", "PASS" if passed else "FAIL")
    return 0 if passed else 1


if __name__ == "__main__":
    sys.exit(main())
