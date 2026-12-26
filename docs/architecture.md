# 架构设计（Architecture）

> 注：本文为 D1 的设计稿；最终实现以 `docs/api.md`、`docs/openapi.yaml` 与源码为准（例如 D6 的 AttachmentService、D2 的 SecurityHeadersFilter）。

**版本** v0.1 · 2026-12-23 · D1

## 1. 设计原则

- **分层、单向依赖**：controller → service → dao → model（依据 Fowler 的 Presentation-Domain-Data 分层）。
- **一个东西只有一个真相来源**：状态转换表只有一张；错误出口只有一个；事务入口只有一个。
- **KISS / YAGNI**：8 天项目，不上框架、不玩抽象；标准 Servlet + JDBC 足够。
- **可测试**：业务规则（状态机）不依赖 Servlet / JDBC，可用 JUnit 直接测。

## 2. 技术栈

| 层 | 选型 |
|---|---|
| 语言 / 构建 | Java 17 · Maven 3.9 · `war` 打包，`finalName=repair-system` |
| Web | Tomcat 10.1.62 · Jakarta Servlet 6.0（`@WebServlet`） |
| 数据 | MySQL 9.6 · `mysql-connector-j` 9.6.0 · 手写 JDBC DAO |
| 前端 | 原生 HTML + CSS + JavaScript（fetch）；无框架无 CDN |
| 密码 | PBKDF2WithHmacSHA256 + 随机盐（JDK 自带） |
| 会话 | HttpSession + JSESSIONID Cookie |
| JSON | 自写 `Json` 工具类 |
| 测试 | JUnit 5（纯逻辑）+ 接口 smoke 脚本 |

## 3. 分层与依赖规则

```
 展示层  webapp (index/student/technician/admin/*.html + js/api.js)
                  │ fetch JSON, Cookie: JSESSIONID
                  ▼
 ┌──────────────────────────────────────────────────────┐
 │ controller/   Servlet  ← HTTP 适配层                   │
 │   路由、取参数、调 service、写 JSON、设置状态码            │
 ├──────────────────────────────────────────────────────┤
 │ service/      用例层：一个用例一个 public 方法             │
 │   权限、业务规则、状态机调用、事务边界、抛 ApiException    │
 ├──────────────────────┬───────────────────────────────┤
 │ state/ + model/      │ dao/   数据访问                   │
 │ 状态机转换表（纯函数）   │ SQL + PreparedStatement + 映射   │
 └──────────────────────┴───────────────────────────────┘
                  ▼
             MySQL  repair_system
 util/（Db Json Password TicketNo Time）· filter/（Encoding OperationLog）
```

**铁律（review 不通过项）**

1. 依赖只允许：controller → service → dao → model；**禁止反向**。
2. controller 不能 import dao；service 不能 import `jakarta.servlet.*`；dao 不能 import service。
3. `model` / `state` 是纯 Java：不 import Servlet、不 import java.sql。
4. **SQL 只出现在 `dao/` 里**。
5. **状态只能由 `TicketStateMachine` 决定**，禁止其它地方 `ticket.setStatus(...)`。
6. 一次 `service` 方法 = 一个事务边界：`Db.inTransaction(conn -> { ... })`。
7. 错误只能由 `ApiException` 抛出，controller 的 BaseServlet 统一 catch。

## 4. 包结构

```
src/main/java/edu/repair/
├── controller/  SessionServlet TicketServlet CategoryServlet UserServlet
│                NotificationServlet StatsServlet AttachmentServlet
├── service/     AuthService TicketService StatsService NotificationService
│                CategoryService UserService AttachmentService
├── state/       TicketStatus TicketAction TicketPriority TicketStateMachine
├── dao/         UserDao TicketDao TicketEventDao CategoryDao
│                NotificationDao StatsDao AttachmentDao
├── model/       User Ticket TicketEvent Category Notification Attachment
├── dto/         CreateTicketRequest AssignRequest TransitionRequest
│                TicketView TicketDetailView UserView PageResult ...
├── exception/   ApiException DbException
├── filter/      EncodingFilter OperationLogFilter
└── util/        Db Json Password TicketNo Time
```

（D1 已建：util 的五个类、state 的三个枚举、model/Role、exception、HealthServlet、PasswordTest。
其余在 D2~D6 补。）

## 5. 统一响应 & 错误码

成功 / 失败都用同一个信封：

```json
{"code":"SUCCESS","message":"操作成功","data":{...}}
{"code":"INVALID_TRANSITION","message":"当前状态不允许该操作","data":null}
```

| HTTP | code | 场景 |
|---|---|---|
| 400 | INVALID_PARAMETER | 参数缺失/格式不对/枚举非法 |
| 401 | UNAUTHORIZED | 没登录 / 会话无效 |
| 403 | FORBIDDEN | 登录了但没权限（越权） |
| 404 | NOT_FOUND | 工单/用户/分类不存在 |
| 409 | CONFLICT / INVALID_TRANSITION | 状态冲突、重复操作、并发 version 冲突 |
| 500 | INTERNAL_ERROR | 未预期异常（日志留栈，响应不爆细节） |

状态码尽量贴 REST 语义：创建 201 + `Location`，删除/退出 204，其余 200。

## 6. 关键机制

### 6.1 状态机 — 唯一裁决方
- `TicketStateMachine` 持有静态转换表：`(from, action) → to`，外加「角色 + 归属」判定。
- `service` 的每个「动作接口」都：查 ticket → 调用状态机（返回新状态或抛 `ApiException(409/403)`）
  → 条件 UPDATE → 写 `ticket_event` → 写通知（同一事务）。

### 6.2 并发：version 乐观锁
```sql
UPDATE ticket
   SET status=?, assignee_id=?, version=version+1, accepted_at=?, updated_at=NOW()
 WHERE id=? AND status=? AND version=?
```
- `affectedRows == 0` → 409「已被别人处理，请刷新」。
- 不用分布式锁 / synchronized（单机 + 小规模，简单为上）。
- 写事件/写通知都在同一个事务里（`Db.inTransaction`）。

### 6.3 DTO 边界
- Service 不外漏 `password_hash` → `UserView`；
- 返回给页面的 `TicketDetailView` 含 `events`、`attachments`、`allowedActions`（当前用户能做哪些按钮）；
- 入参用 `CreateTicketRequest` 等对象；校验在 service 做。
- ADR-0003 有详细理由。

### 6.4 校验分层
- **controller**：参数是否传了、数字转得了吗（格式）。
- **service**：状态对不对、角色/归属对不对、长度/范围等业务约束。
- 数据库：约束（CHECK、FK、UNIQUE）作最后一道防线。

### 6.5 事务
- `Db.inTransaction(...)`：autocommit=false，正常 commit，异常 rollback。
- 典型事务：状态流转 = update ticket + insert ticket_event + insert notification。
- 单条查询用 `Db.inConnection(...)`。

### 6.6 会话与权限
- 登录后 session 放 `SessionUser{id, username, displayName, role}`；
- 每个需要登录的接口第一步 `requireLogin`；角色限制 `requireRole(Role.ADMIN)`；
- 资源归属（是不是我的单）放在 service 判断，失败抛 403。

### 6.7 过滤器
- `EncodingFilter`：request/response 一律 UTF-8；
- `OperationLogFilter`：时间 | IP | 方法 | URI | 状态码 | 耗时 | 用户 | UA，追加写 `logs/repair-operations.log`；
- 过滤器顺序：Encoding → OperationLog（后续在 `web.xml` 或 `@WebFilter` 中声明）。

## 7. 一次请求的路线（以「接单」为例）

```
POST /repair-system/api/tickets/5/transitions   body: action=ACCEPT
  1) OperationLogFilter 记开始
  2) TicketServlet: 取 session → 调 ticketService.transition(id, ACCEPT, actor, note)
  3) TicketService.transition:
       读取 ticket（同连接） → 权限（必须 assignee） → TicketStateMachine.check
       → UPDATE ... WHERE id=? AND status='ASSIGNED' AND version=?
       → affectedRows==0 → 409
       → INSERT ticket_event(ACCEPT, ASSIGNED → IN_PROGRESS)
       → INSERT notification(给报修人)
       → commit
       返回 TicketDetailView
  4) 响应 200 {code:SUCCESS, data:{...}}
  5) OperationLogFilter 记结束（状态码/耗时/用户）
```

## 8. 前端（D3~D6）

- 页面：`index.html` 登录；`student.html` 我的报修；`technician.html` 我的任务；
  `admin.html` 管理台（看板 / 全部工单 / 分类）。
- `js/api.js`：统一 `fetch` 包装（credentials same-origin、401 跳登录、错误 toast）。
- 用户数据只用 `textContent` 写，不用 `innerHTML`（防 XSS）。
- 无第三方框架/CDN，全部本地 CSS/JS。

## 9. 测试

- `PasswordTest`（D1 已有）；`TicketStateMachineTest`（D4，枚举所有合法+非法转换）。
- 接口 smoke：curl / Python；Apifox 集合。
- 负向：401/403/404/409/400；并发接单：两请求 → 一成功一 409。

## 10. 架构决策记录（ADR）

- [ADR-0001 分层与依赖规则](adr/0001-layered-architecture.md)
- [ADR-0002 状态机 + version 乐观锁](adr/0002-state-machine-and-optimistic-lock.md)
- [ADR-0003 DTO 边界](adr/0003-dto-boundary.md)
- [ADR-0004 为什么不用框架](adr/0004-no-framework.md)
