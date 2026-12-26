#!/usr/bin/env python3
"""D6 附件冒烟：上传/详情/下载/越权/类型/大小/同类上限。"""
import http.cookiejar
import json
import struct
import sys
import urllib.error
import urllib.parse
import urllib.request
import uuid
import zlib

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


def png_1x1():
    def chunk(t, d):
        return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    sig = b"\x89PNG\r\n\x1a\n"
    ihdr = struct.pack(">IIBBBBB", 1, 1, 8, 2, 0, 0, 0)
    raw = b"\x00\xff\x00\x00"
    return sig + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b"")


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
                ct = r.headers.get("Content-Type", "")
                if "json" in ct or (raw[:1] == b"{"):
                    return r.status, json.loads(raw), dict(r.headers), raw
                return r.status, None, dict(r.headers), raw
        except urllib.error.HTTPError as e:
            raw = e.read()
            try:
                body = json.loads(raw) if raw[:1] == b"{" else raw.decode("utf-8", "replace")[:200]
            except Exception:
                body = raw.decode("utf-8", "replace")[:200]
            return e.code, body, dict(e.headers), raw

    def login(self, u, p):
        st, b, _, _ = self.call("POST", "/api/sessions", {"username": u, "password": p})
        assert st == 201, (u, st, b)


def upload(client, tid, kind, filename, content, ctype="image/png"):
    boundary = "----dsh" + uuid.uuid4().hex
    parts = []
    parts.append(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"kind\"\r\n\r\n" + kind + "\r\n").encode())
    parts.append(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + filename
                  + "\"\r\nContent-Type: " + ctype + "\r\n\r\n").encode())
    parts.append(content)
    parts.append(("\r\n--" + boundary + "--\r\n").encode())
    body = b"".join(parts)
    req = urllib.request.Request(BASE + "/api/tickets/%s/attachments" % tid, data=body, method="POST")
    req.add_header("Content-Type", "multipart/form-data; boundary=" + boundary)
    try:
        with client.opener.open(req, timeout=30) as r:
            return r.status, json.loads(r.read()), dict(r.headers)
    except urllib.error.HTTPError as e:
        raw = e.read()
        try:
            return e.code, json.loads(raw), dict(e.headers)
        except Exception:
            return e.code, raw.decode("utf-8", "replace")[:200], dict(e.headers)


def main():
    print("== D6 附件（照片）冒烟测试:", BASE)
    stu = Client(); stu.login("20260001", "demo123")
    stu2 = Client(); stu2.login("20260002", "demo456")
    admin = Client(); admin.login("admin", "admin123")
    tech = Client(); tech.login("tech01", "tech123")

    st, b, _, _ = stu.call("POST", "/api/tickets", {
        "title": "D6测试：照片上传", "description": "照片测试", "categoryId": "1",
        "location": "D6测试点", "building": "其他", "priority": "NORMAL"})
    assert st == 201, (st, b)
    tid = b["data"]["id"]
    png = png_1x1()

    # before 上传 + 详情 + 下载
    st, b, hdr = upload(stu, tid, "BEFORE", "坏掉的水龙头.png", png)
    check("学生上传 BEFORE → 201", st == 201 and b["data"]["kind"] == "BEFORE", (st, str(b)[:200]))
    aid = b["data"]["id"] if st == 201 else None
    check("上传响应有 url / 原文件名 / 类型", st == 201 and b["data"]["url"] == "api/attachments/%s" % aid
          and "水龙头" in b["data"]["originalName"] and b["data"]["contentType"] == "image/png", b.get("data"))

    st, b, _, _ = stu.call("GET", "/api/tickets/%s" % tid)
    atts = b["data"].get("attachments", []) if isinstance(b, dict) else []
    check("详情里 attachments 有 1 条 BEFORE", st == 200 and len(atts) == 1 and atts[0]["kind"] == "BEFORE", atts)

    st, _, hdr, raw = stu.call("GET", "/api/attachments/%s" % aid)
    check("登录报修人下载 → 200 image/png 且字节一致", st == 200 and hdr.get("Content-Type", "").startswith("image/png") and raw == png, (st, hdr.get("Content-Type")))
    st, _, _, _ = stu2.call("GET", "/api/attachments/%s" % aid)
    check("别的学生下载 → 403", st == 403, st)
    st, _, _, _ = Client().call("GET", "/api/attachments/%s" % aid)
    check("未登录下载 → 401", st == 401, st)
    st, _, _, _ = admin.call("GET", "/api/attachments/%s" % aid)
    check("管理员下载 → 200", st == 200, st)

    # 角色规则
    st, b, _ = upload(stu, tid, "AFTER", "x.png", png)
    check("学生传 AFTER → 403", st == 403, (st, str(b)[:100]))
    st, b, _ = upload(tech, tid, "BEFORE", "x.png", png)
    check("未派维修工传 BEFORE → 403", st == 403, (st, str(b)[:100]))
    st, b, _ = upload(stu, tid, "BAD", "x.png", png)
    check("kind=BAD → 400", st == 400, (st, str(b)[:100]))

    # 派单 → 接单 → tech 可传 AFTER
    admin.call("POST", "/api/tickets/%s/transitions" % tid, {"action": "ASSIGN", "assigneeId": "2"})
    tech.call("POST", "/api/tickets/%s/transitions" % tid, {"action": "ACCEPT"})
    st, b, _ = upload(tech, tid, "AFTER", "修好了.png", png)
    check("接单后维修工传 AFTER → 201", st == 201 and b["data"]["kind"] == "AFTER", (st, str(b)[:200]))

    # 类型 / 大小
    st, b, _ = upload(stu, tid, "BEFORE", "x.txt", b"hello", "text/plain")
    check("非图片类型 → 400", st == 400, (st, str(b)[:100]))
    big = b"\x00" * (5 * 1024 * 1024 + 100)
    st, b, _ = upload(stu, tid, "BEFORE", "big.png", big)
    check(">5MB → 400", st == 400, (st, str(b)[:100]))

    # 数量上限（同类 5 张）：BEFORE 已有 1 张，再传 4 张到 5，再传第 6 张 400
    for i in range(4):
        st, b, _ = upload(stu, tid, "BEFORE", "p%d.png" % i, png)
    check("传满 5 张 BEFORE 成功", st == 201, (st, str(b)[:100]))
    st, b, _ = upload(stu, tid, "BEFORE", "p6.png", png)
    check("第 6 张 BEFORE → 400", st == 400, (st, str(b)[:100]))

    st, b, _, _ = stu.call("GET", "/api/tickets/%s" % tid)
    check("详情里 attachments 共 6 张（5 BEFORE + 1 AFTER）", len(b["data"].get("attachments", [])) == 6,
          len(b["data"].get("attachments", [])))
    check("detail 的 allowedActions 仍然正常", isinstance(b["data"].get("allowedActions"), list), b["data"].get("allowedActions"))

    print("\n结果: %d passed, %d failed" % (PASS, FAIL))
    return 0 if FAIL == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
