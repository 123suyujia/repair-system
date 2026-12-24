# API 文档

Base URL（本地）：`http://localhost:8080/repair-system`

## 约定

- 请求/响应均为 **UTF-8**。
- 登录后服务端用 `JSESSIONID` Cookie 维持会话（HttpOnly）；浏览器 fetch 需带 `credentials: 'same-origin'`。
- 统一响应信封：

```json
{"code": "SUCCESS", "message": "操作成功", "data": { ... }}
```

- 错误时 `data` 为 `null`，HTTP 状态码表达语义：

| HTTP | code | 含义 |
|---|---|---|
| 400 | INVALID_PARAMETER | 参数缺失 / 格式不对 |
| 401 | UNAUTHORIZED / INVALID_CREDENTIALS | 未登录 / 用户名或密码错误 |
| 403 | FORBIDDEN / ACCOUNT_DISABLED | 无权限 / 账号被停用 |
| 404 | NOT_FOUND | 资源不存在 |
| 405 | METHOD_NOT_ALLOWED | 方法不支持（带 `Allow` 响应头） |
| 409 | INVALID_TRANSITION / CONFLICT | 状态不允许 / 并发冲突（D4 起） |
| 500 | INTERNAL_ERROR | 服务器内部错误 |

## 会话 sessions（D2 已实现）

### POST `/api/sessions` — 登录

- Content-Type：`application/x-www-form-urlencoded`
- 参数：`username`、`password`

成功：**201 Created**，`Location: /repair-system/api/sessions/current`，并 `Set-Cookie: JSESSIONID=…`

```json
{"code":"SUCCESS","message":"登录成功",
 "data":{"id":1,"username":"admin","displayName":"后勤管理员","role":"ADMIN"}}
```

失败：
- 缺参数 → 400 `INVALID_PARAMETER`
- 用户名不存在或密码错 → 401 `INVALID_CREDENTIALS` "用户名或密码错误"
- 账号停用 → 403 `ACCOUNT_DISABLED`

```bash
curl -i -c /tmp/c.txt -X POST http://localhost:8080/repair-system/api/sessions \
  -H 'Content-Type: application/x-www-form-urlencoded; charset=UTF-8' \
  --data 'username=admin&password=admin123'
```

### GET `/api/sessions/current` — 当前登录用户

- 需要登录（Cookie）；200 返回同样的用户 JSON；未登录 → 401 `UNAUTHORIZED`。

```bash
curl -s -b /tmp/c.txt http://localhost:8080/repair-system/api/sessions/current
```

### DELETE `/api/sessions/current` — 退出登录

- 需要登录；会话作废；返回 **204 No Content**（无响应体）。
- 之后再用旧的 Cookie 访问 `current` → 401。

```bash
curl -i -b /tmp/c.txt -X DELETE http://localhost:8080/repair-system/api/sessions/current
```

## 错误示例

```json
{"code":"UNAUTHORIZED","message":"请先登录","data":null}
{"code":"INVALID_CREDENTIALS","message":"用户名或密码错误","data":null}
```

## 后续（D3 起）

- `/api/tickets`、`/api/tickets/{id}`、`/api/tickets/{id}/assignments`、`/api/tickets/{id}/transitions`
- `/api/categories`、`/api/users`、`/api/notifications`、`/api/stats/overview`

## 用户 users（D2 补充，角色守卫）

### GET `/api/users`（?role=STUDENT|TECHNICIAN|ADMIN）

- 仅 **ADMIN** 可用；学生 / 维修工 → 403 `FORBIDDEN`；未登录 → 401。
- 返回数组，每项：`{id, username, displayName, role, phone, enabled}`（**不含 password_hash**）。
- `role` 参数非法 → 400 `INVALID_PARAMETER`。

```bash
curl -s -b /tmp/c.txt "http://localhost:8080/repair-system/api/users?role=TECHNICIAN"
```

## 安全响应头

所有响应带：`X-Content-Type-Options: nosniff`、`X-Frame-Options: DENY`、
`Referrer-Policy: no-referrer`、`Permissions-Policy: geolocation=(), microphone=(), camera=()`。

## 报修单 tickets（D3）

字段：`id, ticketNo, title, description, categoryId, categoryName, location,
reporterId, reporterName, assigneeId, assigneeName, priority, status, version,
dueAt, acceptedAt, completedAt, closedAt, completionNote, rating, ratingComment,
createdAt, updatedAt, overdue`

状态：`PENDING / ASSIGNED / IN_PROGRESS / COMPLETED / CLOSED / CANCELLED`
优先级：`LOW / NORMAL / HIGH / URGENT`（SLA 72/48/24/4 小时，`dueAt = createdAt + SLA`）

### GET `/api/tickets`

登录即可。**按角色自动过滤**：STUDENT 只看自己的（reporterId 自己）；TECHNICIAN 只看
`assigneeId = 自己` 的；ADMIN 看全部。

查询参数（都可选）：`status`、`categoryId`、`keyword`（搜标题/描述/地点/单号）、
`page`（默认 1）、`size`（默认 10，最大 50）。

响应：`{"code":"SUCCESS","data":{"items":[…],"page":1,"size":10,"total":3,"totalPages":1}}`
- `status` 非法 → 400；`page/size` 非法 → 400。

### POST `/api/tickets` — 提交报修（仅 STUDENT）

form-urlencoded：`title`（≤100）、`description`（≤2000）、`categoryId`、`location`（≤120）、
`priority`（可省略，默认 NORMAL）。

成功：**201 Created**，`Location: /repair-system/api/tickets/{id}`，data=新工单：
`status=PENDING, version=0, ticketNo=R<日期>-<4位序号>`，`dueAt` 按优先级算；
同时写一条 `ticket_event`（action=SUBMIT）。

错误：缺字段/分类不存在 → 400；非学生 → 403；未登录 → 401。

### GET `/api/tickets/{id}` — 详情 + 时间线

- 权限：ADMIN 任何；报修人看自己的；维修工看派给自己的；否则 **403**。
- 返回 Ticket 全部字段 + `events: [{id, action, actorId, actorName, fromStatus, toStatus, note, createdAt}]`。
- 不存在 → 404。

### GET `/api/categories`

登录即可。返回 `[{id, name, sort}]`（只返回 active 的分类）。
