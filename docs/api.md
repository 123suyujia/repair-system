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
`status=PENDING, version=0, ticketNo=R<日期>-<工单 id 补零>`（`R20261226-0011`；用 id 生成，并发安全），`dueAt` 按优先级算；
同时写一条 `ticket_event`（action=SUBMIT）。

错误：缺字段/分类不存在 → 400；非学生 → 403；未登录 → 401。

### GET `/api/tickets/{id}` — 详情 + 时间线

- 权限：ADMIN 任何；报修人看自己的；维修工看派给自己的；否则 **403**。
- 返回 Ticket 全部字段 + `events: [{id, action, actorId, actorName, fromStatus, toStatus, note, createdAt}]`。
- 不存在 → 404。

### GET `/api/categories`

登录即可。返回 `[{id, name, sort}]`（只返回 active 的分类）。

## 状态流转 transitions（D4）

### POST `/api/tickets/{id}/transitions`

`Content-Type: application/x-www-form-urlencoded`，登录后调用。
**所有状态迁移只能走这里**（唯一真相来源 `TicketStateMachine`）。

| action | 允许 from → to | 谁 | 额外参数 |
|---|---|---|---|
| ASSIGN | PENDING → ASSIGNED | ADMIN | `assigneeId` 必填（启用中的 TECHNICIAN） |
| REASSIGN | ASSIGNED / IN_PROGRESS → ASSIGNED | ADMIN | `assigneeId` 必填（不能是同一个人） |
| ACCEPT | ASSIGNED → IN_PROGRESS | 被派的维修工 | 无 |
| COMPLETE | IN_PROGRESS → COMPLETED | 被派的维修工 | `note` 必填（处理说明 → completion_note） |
| CONFIRM | COMPLETED → CLOSED | 该单报修人 | `rating` 可选 1–5；`ratingComment` 可选 ≤500 |
| REJECT | COMPLETED → IN_PROGRESS | 该单报修人 | `note` 必填（驳回原因） |
| CANCEL | PENDING → CANCELLED | 该单报修人 | `note` 可选 |

成功：**200**，`data` 是更新后的 TicketDetailView（含 `events`、`allowedActions`、`version` 已 +1）。
**每次流转 version +1，并在同一事务里写 ticket_event + notification。**

错误判定顺序：未登录 401 → action 格式不对 400 → 工单不存在 404 → 角色/归属不对 403 → 当前状态不允许 409；其它业务校验（assigneeId/note 是否必填等）为 400。

| HTTP | 场景 |
|---|---|
| 400 | action 非法/缺必填 note/assigneeId 不存在或不是维修工/评分不在 1–5 |
| 403 | 角色不对；不是这张单的报修人；不是被派的维修工 |
| 404 | 工单不存在 |
| 409 `INVALID_TRANSITION` | 当前状态不允许该 action（如对已关闭的单再 CONFIRM） |
| 409 `CONFLICT` | 乐观锁冲突：`UPDATE ... WHERE id=? AND status=? AND version=?` 影响 0 行（别人先改了） |

其它行为：
- COMPLETE 会写 `completed_at`、`completion_note`；REJECT 会清空这两个字段（返工）。
- ACCEPT 写 `accepted_at`；REASSIGN 清空 `accepted_at`（新维修工要重新接单）。
- CONFIRM 写 `closed_at`、`rating`、`rating_comment`；CANCEL 也写 `closed_at` 作为终态时间。
- `GET /api/tickets/{id}` 的 `allowedActions` 列出**当前用户此刻**能做的动作（前端按它画按钮）。

### 超时筛选（D5）

`GET /api/tickets?overdue=true|false`（可与 status/categoryId/keyword/page/size 一起用）。
`overdue = due_at < NOW() AND status NOT IN ('CLOSED','CANCELLED')`，详情/列表里的 `overdue` 布尔字段同义。

## 看板 stats（D5）

### GET `/api/stats/overview`

登录即可；**范围按角色自动限定**：ADMIN 全部 / STUDENT 自己报的 / TECHNICIAN 派给自己的。

| 字段 | 含义 |
|---|---|
| scope | 当前角色：ADMIN / STUDENT / TECHNICIAN |
| total | 范围内的工单总数 |
| byStatus | 6 个状态计数（合计 = total） |
| overdue | 超时未关闭的单数 |
| mttrHours | MTTR：有 `completed_at` 的单，`completed_at - created_at` 均值（小时，四舍五入 2 位；没有则 null） |
| slaEvaluated | 有 completedAt 的单数（SLA 分母） |
| slaMet | 其中 `completed_at <= due_at` 的数量 |
| slaMetRate | slaMet / slaEvaluated（0–1；无则 null） |
| satisfactionAvg / satisfactionCount | 有评分的单的 AVG(rating) / 评价条数 |
| byCategory | `[{categoryId, name, count}]` — 分类分布，count 合计 = total |
| highFrequency | 近 7 天、同 location + 同 category、非 CANCELLED、**≥3 单** → `[{location, categoryId, categoryName, count, latestTicketId}]` |

### GET `/api/users/technicians`（D5，仅 ADMIN）

派单时用：启用中的维修工 + **当前在办单数**（status in ASSIGNED / IN_PROGRESS），按负载升序：

```json
{"id":2,"username":"tech01","displayName":"王师傅","phone":"13800000001","activeCount":2}
```

## 通知 notifications（D5）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/notifications?unread=true|false&page=1&size=20` | 我的通知（size ≤ 50）。`data={items,page,size,total,totalPages,unread}`；item: `{id,ticketId,ticketNo,ticketTitle,type,content,read,createdAt}` |
| GET | `/api/notifications/unread-count` | `{"count": n}` |
| POST | `/api/notifications/{id}/read` | 标记一条已读；只能标自己的（别人的 → 404） |
| POST | `/api/notifications/read-all` | 全部已读 → `{"updated": n}` |

通知触发：SUBMITTED → 管理员；ASSIGNED/REASSIGNED → 新维修工 + 报修人（改派还通知原维修工）；
ACCEPTED / COMPLETED → 报修人；CLOSED / REJECTED → 维修工；CANCELLED → 管理员。

## 附件 attachments（D6）

### POST `/api/tickets/{id}/attachments` — 上传照片

`Content-Type: multipart/form-data`，字段：`file`（图片文件，必填）、`kind`（`BEFORE` | `AFTER`）、`note`（可选，图片说明 ≤255 字；v1.3.0）。

成功：**201 Created**，`Location: /repair-system/api/attachments/{id}`，`data` = AttachmentView：

```json
{"id":1,"ticketId":11,"kind":"BEFORE","originalName":"坏掉的水龙头.png","contentType":"image/png",
 "sizeBytes":69,"uploaderName":"张三","createdAt":"2026-12-26 10:33:10","note":"水龙头正下方接口","url":"api/attachments/1"}
```

规则（服务端强制）：

| kind | 谁能传 | 工单状态 |
|---|---|---|
| BEFORE | 该单报修人（STUDENT） | 非 CLOSED / CANCELLED |
| AFTER | 被派的维修工 | IN_PROGRESS / COMPLETED |

- 类型：jpg / png / webp / gif；大小 ≤ **5 MB**；同一工单同一 kind 最多 **5 张**
- 落盘文件名 = 随机 UUID + 扩展名（不信任原始文件名）；上传目录 `$CATALINA_BASE/repair-uploads`
  （可用环境变量 `REPAIR_UPLOAD_DIR` 覆盖）
- 400：kind 非法 / 不是图片 / 超 5MB / 超 5 张 / 状态不允许；403：角色或归属不对；404：工单不存在

### GET `/api/attachments/{id}` — 取图片（inline）

- 需登录；权限与工单详情一致（管理员 / 该单报修人 / 被派维修工），否则 403；不存在 404
- 返回原始图片字节，`Content-Type` 同上传类型，`Content-Disposition: inline; filename*=UTF-8''…`

### 详情里的 `attachments`

`GET /api/tickets/{id}` 的返回新增 `attachments` 数组（AttachmentView[]，含 `url` 相对路径）。

## 导出与操作日志（v1.0.2）

### GET `/api/tickets/export` — CSV 导出（仅 ADMIN）

- 查询参数与 `GET /api/tickets` 相同：`status`、`categoryId`、`keyword`、`overdue`
- 响应：`200`，`Content-Type: text/csv; charset=UTF-8`，`Content-Disposition: attachment; filename="tickets.csv"`，
  带 UTF-8 BOM；最多 10000 条
- 列：单号,标题,分类,地点,优先级,状态,报修人,维修工,报修时间,期望完成,完工时间,关闭时间,是否超时,评分,评价
- CSV 转义：字段统一加双引号，内部双引号翻倍
- 学生/维修工 → 403；未登录 → 401

### 操作日志

`OperationLogFilter`（web.xml 第三道过滤器）把每个请求追加写
`$CATALINA_BASE/logs/repair-operations.log`：
`时间 | IP | 方法 | URI | 状态码 | 耗时 | 用户 | User-Agent`。不记录请求体（避免密码入日志）。


## v1.1.0 宿管楼栋 + 操作日志

- 新角色 **DORM_MANAGER**（宿管，只读）；登录/current 的 SessionUser 新增 `building` 字段
- `TicketView` 新增 `building`（新建报修必填：`building` 表单字段，取值来自 `/api/buildings`）
- 宿管 `GET /api/tickets`、`/api/stats/overview` 只返回 `building = 自己楼栋` 的数据；详情跨楼栋 403；
  `allowedActions` 为空；`POST /transitions` 403；`/api/users`、`/api/users/technicians`、`/api/tickets/export`、`/api/audit-logs` 均 403
- `GET /api/buildings`（登录可见）→ `["图书馆","教学楼A","3号宿舍楼",…]`（11 个，含"其他"）
- `GET /api/audit-logs?keyword=&page=&size=`（仅 ADMIN）→ 读 `repair-operations.log`：
  `{items:[{time,ip,method,uri,status,ms,user,ua}],page,size,total,totalPages}`（新的在前，size≤200，默认 50）
- 页面：`audit.html`（管理员操作日志）；宿管登录后进入 `admin.html`（标题「楼栋看板 · 3号宿舍楼」）

## v1.2.0 资产台账 / 二维码

- `GET /api/assets?keyword=&building=&categoryId=&status=&page=&size=`（登录可见）
  → `{items:[AssetView], page,size,total,totalPages}`；**宿管强制只看自己楼栋**（传入别的 building 也被覆盖）
  - AssetView: `id, code, name, categoryId, categoryName, building, location, status, note, createdAt, openTicketCount`
  - status: `NORMAL | REPAIRING | RETIRED`
- `GET /api/assets/{id}` → AssetView 字段 + `tickets: TicketView[]`（历史工单；按查看人过滤：
  ADMIN/宿管=全部，STUDENT=自己的，TECHNICIAN=派给自己的）
  - 宿管看别楼栋的资产 → 403；不存在 → 404
- `POST /api/assets`（仅 ADMIN）form: `code,name,categoryId,building,location,note,status` → 201
  （code 2–32 位字母/数字/-/_，唯一；重复 400）
- `POST /api/assets/{id}`（仅 ADMIN）同字段（**code 不可改**）→ 200 更新后 AssetView
- `POST /api/tickets` 新增可选字段 `assetId`：选了就用资产的 分类/楼栋/地点 覆盖表单值；
  资产不存在或 `RETIRED` → 400
- TicketView 新增：`assetId, assetCode, assetName`（可空）
- 前端：`assets.html`（列表 + ADMIN 增改；宿管只读本楼栋）、`asset.html?id=`（详情 + 二维码 + 历史工单）、
  `new-ticket.html?asset=CODE` 自动预选设备；`index.html?asset=CODE` 登录后直达预填

## v1.2.1 预约上门 + 催办

- `POST /api/tickets` 新增可选字段 `preferredAt`（`YYYY-MM-DDTHH:mm` 或 `YYYY-MM-DD HH:mm:ss`）：
  必须晚于现在、≤60 天；不规范/过去/太远 → 400；不传 → null
- `TicketView` 新增 `preferredAt`（null 或 `YYYY-MM-DD HH:MM:SS`）
- `POST /api/tickets/{id}/urge` — 报修人催办（可带 `note` ≤500）：
  - 仅该单报修人（否则 403）；工单未结束（CLOSED/CANCELLED → 409 `INVALID_STATE`）
  - 同一单 24h 内只能催一次（→ 429 `TOO_MANY_REQUESTS`）
  - 写 `ticket_event`：`action=URGE`，`from_status=to_status=当前状态`，不改 status/version
  - 通知管理员：type=`URGED`，content 以「催办：」开头
  - 成功 200 返回 TicketDetailView（含最新 events）

## v1.2.2 预防性维护 / 报表增强

### 保养计划（全接口仅 ADMIN）

- `GET /api/maintenance-plans?filter=all|overdue|soon|due&page=1&size=20`
  → `{items:[MaintenancePlanView], page,size,total,totalPages}`
  - MaintenancePlanView: `id, assetId, assetCode, assetName, building, title, cycleDays, lastDoneAt, nextDueAt, enabled, dueState`
  - dueState: `OVERDUE`（next_due_at < NOW()）/ `DUE_SOON`（<= NOW()+7 天）/ `OK`
  - filter=due = overdue + soon
- `GET /api/maintenance-plans/summary` → `{overdue, dueSoon, total}`
- `POST /api/maintenance-plans` form `assetId, title, cycleDays`（1–3650）→ 201
- `POST /api/maintenance-plans/{id}/done` → `last_done_at=NOW()`、`next_due_at=NOW()+cycle_days`
  - 不存在 → 404；学生 / 宿管 → 403
- 学生/宿管/未登录调用 → 403 / 403 / 401

### 看板新增字段（`GET /api/stats/overview`）

- `topLocations`: `[{location, count}]` — 当前角色范围内 Top5 高发地点（按工单数降序，含取消）
- `monthlyTrend`: `[{month:"2026-12", count}]` — 近 6 个月逐月（按 created_at；没单的月补 0），最后一个月=当前月

## v1.3.0 学生现场照片 + 图片说明

- `POST /api/tickets/{id}/attachments` 新增可选 multipart 字段 `note`（≤255 字，超出 → 400；空串→NULL）
  - 上传权限不变：BEFORE 仅该单报修人、未结束；AFTER 仅被派维修工、IN_PROGRESS/COMPLETED
  - 旧调用不带 note 仍可用（note=null）
- `AttachmentView` 新增 `note`（null 或字符串）
- 新建报修页（new-ticket）：可选多张现场照片（最多 5 张 / 每张 ≤5MB / jpg/png/webp/gif）+ 图片说明；
  先建单，再逐张 `kind=BEFORE` 上传。失败不丢单，详情页可继续补传
- 详情页照片下方显示「说明：…」；「补充报修照片」也有说明输入
