#!/usr/bin/env python3
"""v1.3.0 学生现场照片 + 图片说明：BEFORE 上传带 note、可选、255 边界、详情回显；AFTER note。"""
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
    return (b"\x89PNG\r\n\x1a\n"
            + chunk(b"IHDR", struct.pack(">IIBBBBB", 1, 1, 8, 2, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(b"\x00\xff\x00\x00"))
            + chunk(b"IEND", b""))


class Client:
    def __init__(self):
        self.jar = http.cookiejar.CookieJar()
        self.opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.jar))

    def raw(self, req):
        try:
            with self.opener.open(req, timeout=20) as r:
                return r.status, r.read(), dict(r.headers)
        except urllib.error.HTTPError as e:
            return e.code, e.read(), dict(e.headers)

    def call(self, method, path, form=None):
        data = urllib.parse.urlencode(form).encode("utf-8") if form is not None else None
        req = urllib.request.Request(BASE + path, data=data, method=method)
        if form is not None:
            req.add_header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
        st, raw, _ = self.raw(req)
        try:
            body = json.loads(raw) if raw[:1] == b"{" else None
        except Exception:
            body = None
        return st, body, raw

    def login(self, u, p):
        st, b, _ = self.call("POST", "/api/sessions", {"username": u, "password": p})
        assert st == 201, (u, st)


def upload(cli, tid, kind, filename, content, note=None):
    boundary = "----dsh" + uuid.uuid4().hex
    parts = []
    parts.append(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"kind\"\r\n\r\n" + kind + "\r\n").encode())
    if note is not None:
        parts.append(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"note\"\r\n\r\n" + note + "\r\n").encode())
    parts.append(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + filename
                  + "\"\r\nContent-Type: image/png\r\n\r\n").encode())
    parts.append(content)
    parts.append(("\r\n--" + boundary + "--\r\n").encode())
    body = b"".join(parts)
    req = urllib.request.Request(BASE + "/api/tickets/%d/attachments" % tid, data=body, method="POST")
    req.add_header("Content-Type", "multipart/form-data; boundary=" + boundary)
    st, raw, _ = cli.raw(req)
    try:
        b = json.loads(raw)
    except Exception:
        b = None
    return st, b


def detail(cli, tid):
    st, b, _ = cli.call("GET", "/api/tickets/%d" % tid)
    return st, b["data"] if st == 200 else {}


def main():
    print("== v1.3.0 学生现场照片 + 图片说明 冒烟测试:", BASE)
    stu = Client(); stu.login("20260001", "demo123")
    admin = Client(); admin.login("admin", "admin123")
    tech = Client(); tech.login("tech01", "tech123")

    st, b, _ = stu.call("POST", "/api/tickets", {
        "title": "v1.3.0测试：上传现场照片", "description": "测试图片说明",
        "categoryId": "1", "location": "v1.3.0测试点", "building": "其他", "priority": "NORMAL"})
    check("学生建单（不带照片）→ 201", st == 201, st)
    tid = b["data"]["id"]
    png = png_1x1()

    note1 = "墙角插座左上方——冒火花"
    st, b = upload(stu, tid, "BEFORE", "site.png", png, note=note1)
    check("BEFORE 上传带 note → 201", st == 201, st)
    check("响应带 note", st == 201 and b["data"].get("note") == note1, b and b.get("data", {}).get("note"))
    aid1 = b["data"]["id"] if st == 201 else None

    st, d = detail(stu, tid)
    check("详情 attachments 含 note", st == 200 and any(a.get("note") == note1 for a in d.get("attachments", [])),
          [a.get("note") for a in d.get("attachments", [])][:2])

    st, b = upload(stu, tid, "BEFORE", "nonote.png", png)
    check("旧调用（不带 note）兼容 → 201 且 note=null", st == 201 and b["data"].get("note") is None, st)

    st, b = upload(stu, tid, "BEFORE", "toolong.png", png, note="x" * 256)
    check("note 256 字 → 400", st == 400, st)

    longnote = "长" * 255
    st, b = upload(stu, tid, "BEFORE", "long.png", png, note=longnote)
    check("note 255 字 → 201 且完整保存", st == 201 and b["data"].get("note") == longnote, st)

    st, b = upload(stu, tid, "BEFORE", "blank.png", png, note="")
    check("note 空串 → 201 且存 null", st == 201 and b["data"].get("note") is None, st)

    st, d = detail(stu, tid)
    check("详情共 4 张 BEFORE 照片", st == 200 and len([a for a in d.get("attachments", []) if a["kind"] == "BEFORE"]) == 4,
          len(d.get("attachments", [])))
    check("4 张 note 回显正确（含长说明）", [a.get("note") for a in d.get("attachments", [])] == [note1, None, longnote, None],
          [a.get("note") for a in d.get("attachments", [])])

    st, d2 = admin.call("GET", "/api/tickets/%d" % tid)[0], admin.call("GET", "/api/tickets/%d" % tid)[1]["data"]
    check("管理员也能看到同一批图片说明", st == 200 and any(a.get("note") == note1 for a in d2["attachments"]), st)

    st, raw, headers = stu.raw(urllib.request.Request(BASE + "/api/attachments/%d" % aid1))
    check("带 note 的照片仍可下载（image/png）", st == 200 and raw == png and "image/png" in headers.get("Content-Type", ""), (st, len(raw)))

    # 维修工 AFTER 说明
    st, b, _ = tech.call("GET", "/api/tickets?size=50")
    items = b["data"]["items"] if st == 200 else []
    inprog = [x for x in items if x["status"] == "IN_PROGRESS"]
    check("维修工列表有 IN_PROGRESS 单（种子 id 5）", st == 200 and len(inprog) >= 1, [x["status"] for x in items][:5])
    if inprog:
        wtid = inprog[0]["id"]
        after_note = "已更换新阀芯，图是完工后的样子"
        st, b = upload(tech, wtid, "AFTER", "after.png", png, note=after_note)
        check("维修工 AFTER 带 note → 201 且回显", st == 201 and b["data"].get("note") == after_note, st)
        st, d = detail(tech, wtid)
        check("AFTER 的 note 在详情中", any(a["kind"] == "AFTER" and a.get("note") == after_note for a in d.get("attachments", [])),
              [(a["kind"], a.get("note")) for a in d.get("attachments", [])][-2:])

    print("\n结果: %d passed, %d failed" % (PASS, FAIL))
    return 0 if FAIL == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
