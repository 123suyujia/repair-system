#!/usr/bin/env python3
"""v1.0.2 冒烟：管理员 CSV 导出（筛选/转义/权限） + 操作日志 Filter 写入。"""
import csv
import http.cookiejar
import io
import json
import os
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
                return r.status, r.read(), dict(r.headers)
        except urllib.error.HTTPError as e:
            return e.code, e.read(), dict(e.headers)

    def login(self, u, p):
        st, b, _ = self.call("POST", "/api/sessions", {"username": u, "password": p})
        assert st == 201, (u, st)


def parse_csv(raw):
    text = raw.decode("utf-8")
    if text.startswith("\ufeff"):
        text = text[1:]
    return list(csv.reader(io.StringIO(text)))


def main():
    print("== v1.0.2 导出与操作日志 冒烟测试:", BASE)
    admin = Client(); admin.login("admin", "admin123")
    stu = Client(); stu.login("20260001", "demo123")

    st, raw, hdr = admin.call("GET", "/api/tickets/export")
    check("管理员导出 → 200 text/csv", st == 200 and "text/csv" in hdr.get("Content-Type", ""), hdr.get("Content-Type"))
    check("带 Content-Disposition attachment", "attachment" in hdr.get("Content-Disposition", ""), hdr.get("Content-Disposition"))
    check("有 UTF-8 BOM", raw.startswith(b"\xef\xbb\xbf"), raw[:3])
    rows = parse_csv(raw)
    check(" CSV 表头含 单号/状态/报修人", "单号" in rows[0] and "状态" in rows[0] and "报修人" in rows[0], rows[0][:3])

    st, b, _ = admin.call("GET", "/api/tickets?size=50")
    total = json.loads(b)["data"]["total"]
    check("导出行数 == 列表 total (%d)" % total, len(rows) - 1 == total, len(rows) - 1)

    st, b, _ = admin.call("GET", "/api/tickets?status=PENDING&size=50")
    pending_total = json.loads(b)["data"]["total"]
    st, raw2, _ = admin.call("GET", "/api/tickets/export?status=PENDING")
    rows2 = parse_csv(raw2)
    check("status=PENDING 过滤导出 %d 行" % pending_total, len(rows2) - 1 == pending_total, len(rows2) - 1)

    st, raw3, _ = stu.call("GET", "/api/tickets/export")
    check("学生导出 → 403", st == 403, st)
    st, _, _ = Client().call("GET", "/api/tickets/export")
    check("未登录导出 → 401", st == 401, st)

    # CSV 转义：逗号 + 双引号
    evil = '导出测试,带"引号"的标题'
    st, b, _ = stu.call("POST", "/api/tickets", {
        "title": evil, "description": "x", "categoryId": "1", "location": "导出测试点", "building": "其他", "priority": "NORMAL"})
    new_id = json.loads(b)["data"]["id"] if st == 201 else None
    st, raw4, _ = admin.call("GET", "/api/tickets/export")
    rows4 = parse_csv(raw4)
    titles = [r[1] for r in rows4[1:]]
    check("CSV 转义正确：逗号/引号原样还原", evil in titles, [t for t in titles if "导出" in t][:2])

    # 操作日志
    log = os.path.expanduser("~/apps/apache-tomcat-10.1.62/logs/repair-operations.log")
    ok = os.path.isfile(log)
    content = open(log, encoding="utf-8", errors="replace").read() if ok else ""
    check("操作日志文件存在", ok, log)
    check("日志里有导出请求 + 用户名 admin", "/api/tickets/export" in content and "| admin |" in content, content[-200:])
    check("日志行含 IP / 方法 / 状态码 / 耗时", "| 127.0.0.1 |" in content and "| 200 |" in content and "ms |" in content, "")

    print("\n结果: %d passed, %d failed" % (PASS, FAIL))
    return 0 if FAIL == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
