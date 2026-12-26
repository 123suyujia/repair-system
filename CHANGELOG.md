# Changelog

## [v1.3.0] - 2026-12-27（学生现场照片 + 图片说明）

### Added
- 新建报修直接传「现场照片」：多选最多 5 张、每张 ≤5MB（jpg/png/webp/gif），缩略预览 + 「图片说明」≤255 字
- 流程：先建单成功 → 逐张以 BEFORE 上传；某张失败不丢单，跳详情并 `photoError` 提示，可在详情页继续补传
- `attachment.note VARCHAR(255) NULL`（迁移 `db/migrations/v1.3.0.sql`）+ `AttachmentView.note`
- 详情页照片显示「说明：…」；「补充报修照片」上传框也有说明输入（≤255）
- 学生首页提示：新建报修可直接上传现场照片
- `scripts/smoke_student_photos.py` 15 项

### Changed
- 测试：**327 断言**（14 JUnit + 313 接口冒烟，12 套：22/26/46/40/17/25/12/33/29/21/27/15）
- README 测试列表修正为 12 套；api / openapi / database / test-report / demo / PROGRESS 更新
- 兼容：旧的上传调用不带 note 仍可（note=NULL）

## [v1.2.2] - 2026-12-27（预防性维护 + 报表增强）

### Added
- 新表 `maintenance_plan`：asset_id / title / cycle_days / last_done_at / next_due_at / enabled
  + 迁移 `db/migrations/v1.2.2.sql`；seed 5 条（2 逾期、1 条 7 天内到期、2 正常）
- `GET /api/maintenance-plans?filter=all|overdue|soon|due&page=&size=`（ADMIN：列表带 dueState）
- `GET /api/maintenance-plans/summary` → `{overdue, dueSoon, total}`
- `POST /api/maintenance-plans`（assetId,title,cycleDays 1–3650）→ 201；
  `POST /api/maintenance-plans/{id}/done` → last_done=NOW、next_due=NOW+cycle_days
- 页面 `maintenance.html`：逾期/7天到期/总数 KPI、filter、新增计划、标记完成
- `StatsOverview` 新增 `topLocations`（Top5 高发地点）与 `monthlyTrend`（近 6 个月，空月补 0），都按角色范围
- admin 看板：Top5 地点、近 6 个月趋势、保养提醒卡（逾期/即将到期）+ 「保养计划 →」入口
- `scripts/smoke_maintenance.py` 27 项

### Changed
- 测试：**312 断言**（14 JUnit + 298 接口冒烟，11 套：22/26/46/40/17/25/12/33/29/21/27）
- 文档：api / openapi（24 paths / 22 schemas）/ database（8 张表）/ test-report / README / demo / PROGRESS

## [v1.2.1] - 2026-12-27（预约上门时段 + 催办）

### Added
- `ticket.preferred_at DATETIME NULL`（可选期望上门时间）+ 迁移 `db/migrations/v1.2.1.sql`
- `TicketView.preferredAt`；新建报修 `preferredAt`（datetime-local，可选）；详情显示「期望上门」；三端列表加「期望上门」列
- `POST /api/tickets/{id}/urge`（仅该单报修人、工单未结束、24h 一次）：
  写 `ticket_event` 的 `URGE`（from=to=当前状态，不改状态/version）+ 通知管理员 `URGED`；
  24h 内再催 → 429 `TOO_MANY_REQUESTS`；已结束 → 409 `INVALID_STATE`
- 前端：学生（报修人 + 未结束）详情页出现「催办」框（可选说明）；时间线显示「张三 · 催办」
- `scripts/smoke_appointment.py` 21 项

### Changed
- 测试：**285 断言**（14 JUnit + 271 接口冒烟，10 套：22/26/46/40/17/25/12/33/29/21）
- 修复：URGE 时间线不再显示「待派单 → 待派单」箭头
- README / api / openapi / database / test-report / demo-script / PROGRESS 更新

## [v1.2.0] - 2026-12-27（资产台账 + 二维码扫码报修）

### Added
- 新表 `asset`（code 唯一 / name / category_id / building / location / status NORMAL·REPAIRING·RETIRED / note）
- `ticket.asset_id`（可空、FK ON DELETE SET NULL、索引）+ `TicketView` 的 `assetId/assetCode/assetName`
- `GET /api/assets`（列表/筛选/分页；宿管强制本楼栋）、`GET /api/assets/{id}`（详情 + 该设备历史工单）
- `POST /api/assets`、`POST /api/assets/{id}`（ADMIN 新增/修改；code 不可改）
- 选资产报修：`POST /api/tickets` 可带 `assetId` → 自动用资产的 楼栋/分类/地点（不允许对停用资产报修）
- 页面：`assets.html`（资产列表 + ADMIN 新增/编辑；宿管只读本楼栋）、`asset.html`（详情 + **二维码** + 历史工单 + 为该设备报修）
- 本地 `js/vendor/qrcode.min.js`（无 CDN）；二维码 = `index.html?asset=<code>` → 登录后直达 new-ticket 预填
- `new-ticket.html`「关联设备」下拉（选后自动带出 楼栋/分类/地点）；ticket 详情 → 资产链接
- `db/migrations/v1.2.0.sql`；`seed.sql` 10 个演示资产 AS-0001…AS-0010；truncate 加 asset
- `scripts/smoke_asset.py` 29 项

### Changed
- 测试：**264 断言**（14 JUnit + 250 接口冒烟，9 套：22/26/46/40/17/25/12/33/29）
- README「7 张表」+ 资产亮点 + 页面；api / openapi（20 paths / 20 schemas）/ database / test-report

## [v1.1.1] - 2026-12-26

### Changed
- 登录页直接列出 7 个演示账号（管理员 / 2 维修工 / 2 学生 / 2 宿管）—— 点一下自动填入用户名和密码

## [v1.1.0] - 2026-12-26（按抖音视频「完整度四问」：宿管楼栋 + 操作日志）

### Added
- 新角色 **DORM_MANAGER 宿管**（只读）：`app_user.building` + `app_user.role` ENUM 加 DORM_MANAGER
- `ticket.building`（楼栋/区域）+ 索引 `idx_ticket_building_created`；`TicketDao.Scope` 加 BUILDING
- 数据范围：宿管 → 只有本楼栋（列表 / 详情 / 看板）；`checkCanView` + `StatsService` 同步；
  `allowedActions=[]`、不能流转、不能看用户/导出/审计
- `GET /api/buildings`（楼栋列表，登录可见）；`new-ticket.html` 楼栋下拉；详情显示楼栋
- seed：`dorm01/dorm123` → 3号宿舍楼；`dorm02/dorm123` → 5号宿舍楼；10 条工单 building 回填
- 迁移脚本 `db/migrations/v1.1.0.sql`
- `AuditLogService` + `AuditLogServlet`：`GET /api/audit-logs?keyword=&page=&size=`（仅 ADMIN，读操作日志文件）
- `audit.html` + `js/audit.js` 操作日志页；admin.html 加入口；宿管登录进 `admin.html`（标题「楼栋看板 · 3号宿舍楼」）
- `scripts/smoke_dorm_audit.py` 33 项（楼栋隔离 / 只读 / 看板范围 / 新建带楼栋 / 审计权限）
- `util/OperationLog`（日志路径单处维护，filter 写 / service 读）

### Changed
- 测试：**235 断言**（14 JUnit + 221 接口冒烟，8 套脚本：22/26/46/40/17/25/12/33）
- `smoke_auth` 的 /api/users 人数 5 → 7；旧 smoke 的新建报修都补 `building`
- 文档：api / openapi / database / test-report / README

## [v1.0.2] - 2026-12-26（对标真实运营系统的加性补齐）

### Added
- `OperationLogFilter`（补齐 R-23）：`时间 | IP | 方法 | URI | 状态码 | 耗时 | 用户 | UA`
  → `$CATALINA_BASE/logs/repair-operations.log`；不记请求体；写失败不影响业务；web.xml 注册
- `GET /api/tickets/export`（仅 ADMIN）：CSV + UTF-8 BOM，支持 status/categoryId/keyword/overdue 筛选，
  最多 10000 条，CSV 转义（逗号/双引号）；`admin.html` 工具栏「导出 CSV」按钮跟随当前筛选
- `scripts/smoke_export_audit.py` 12 项（CSV 表头/行数/筛选/转义/403/401 + 日志文件验证）

### Changed
- 测试：190 → **202 断言**（14 JUnit + 188 接口冒烟，7 套脚本）；`run_all_smoke.sh` 纳入新脚本
- docs/test-report：R-23 由「未做」改为 ✅，加第 7 节；README 数字与版本更新

### Not done（有意不做，避免大改）
资产台账+二维码、预约上门、巡检/预防性维护、自动路由、催办 —— 需要动表与多页面，属于下一期。

## [v1.0.1] - 2026-12-26（多学生规模复查）

### Fixed
- **并发提交报修单号冲突 → 500**：原「SELECT 当天 MAX(ticket_no)+1」在 10 线程并发下 9/10 都 500。
  改为：先用唯一临时串（20 字符）插入拿自增 id → 再写正式单号 `R<日期>-<id 补零>`。
  修后 10 线程 10/10 → 201 且 10 个单号唯一；30 个不同学生并发 30/30 → 201 唯一。
- **DB 连接**：`DriverManager.getConnection` 每次新建 → Tomcat JDBC 连接池
  （initial 2 / minIdle 2 / maxIdle 10 / maxActive 20 / maxWait 3000ms / validationQuery SELECT 1 / 空闲校验）；
  新增 `listener/DbPoolListener` 在应用停止时关闭池。

### Changed
- `ticket` 表新增复合索引：`idx_ticket_reporter_created(reporter_id, created_at)`、
  `idx_ticket_assignee_created(assignee_id, created_at)`、`idx_ticket_status_created(status, created_at)`
  （学生/维修工/状态列表按 `ORDER BY created_at DESC` 不再 filesort）
- 新增 `scripts/smoke_scale.py`：临时 30 个学生账号 → 30 人同时登录并提交 → 全 201 + 单号唯一
- 文档：单号规则（id 型）、索引说明、测试报告增加规模验证段

## [v1.0.0] - 2026-12-26（D8 · 首个正式版）

### Added
- README 定稿：项目简介、亮点、截图、技术栈、快速开始、文档索引、版本历史、已知边界
- `docs/demo-script.md`：5–8 分钟演示脚本（含话术与 curl 例子）
- `docs/release-notes-v1.0.0.md`：发布说明 / 质量数据 / 已知边界

### Changed
- 版本号 1.0.0（pom + `/api/health`）
- 最终部署 + 演示走查通过

## [v0.9.0] - 2026-12-26（D7）

### Added
- `docs/openapi.yaml`：OpenAPI 3.0.3（16 paths / 15 schemas，覆盖全部接口）
- `docs/test-report.md`：50 条场景用例、190 个断言、需求 R-01~R-25 覆盖、修 bug 记录、已知边界
- `scripts/smoke_security.py`：25 项（SQLi 登录/搜索/参数、mass assignment、XSS 文本化、
  会话固定、HttpOnly、安全头、对象级越权）
- `scripts/run_all_smoke.sh`：一键跑 6 套接口冒烟（176 个断言）
- `JsonTest`（5 条）：引号/反斜杠/控制字符/代理字符转义、Map/List 序列化
- 浏览器 E2E：XSS 页面 `window.__xss` undefined、无 script/img 注入

### Changed
- 测试合计：JUnit 14 + 接口冒烟 176 = **190 个断言** 全绿
- README 补 docs 链接

## [v0.6.0] - 2026-12-26（D6）

### Added
- 照片上传 `POST /api/tickets/{id}/attachments`（multipart：`file` + `kind`）；下载 `GET /api/attachments/{id}`
- `model/Attachment`、`AttachmentDao`、`AttachmentService`、`AttachmentServlet`、`AttachmentView`
- 规则：BEFORE 仅该单报修人（工单结束前），AFTER 仅被派维修工（IN_PROGRESS/COMPLETED）；
  jpg/png/webp/gif、≤5MB、同类最多 5 张；UUID 存储名；上传目录 `$CATALINA_BASE/repair-uploads`
  （`REPAIR_UPLOAD_DIR` 可覆盖）；下载带与详情相同的权限检查
- 详情接口新增 `attachments`；前端 `ticket.html` 5 步进度条、照片网格、后台上传控件
- 按角色自动改「返回」链接（学生→我的报修 / 维修工→我的任务 / 管理员→管理看板）
- 响应式 CSS 补充（手机上的表格横向滚动等）；修 `.btn-sm.btn-primary` 被登录页全宽规则撑满的 bug
- `docs/screenshots/` 7 张截图（登录 / 学生列表 / 详情进度条+照片 / 通知 / 手机 / 看板 / 我的任务）
- `scripts/smoke_photos.py` 17 项（上传/下载/越权/类型/5MB/5 张上限）

## [v0.5.0] - 2026-12-26（D5）

### Added
- 超时筛选：`GET /api/tickets?overdue=true|false`；列表/详情的 overdue 标记，前端「已超时」徽标
- `GET /api/stats/overview`：total、byStatus、overdue、MTTR、SLA 达成率、满意度、分类分布、
  7 天高频故障（同地点+同分类 ≥3 单）；按角色限定范围（管理员全局 / 学生自己 / 维修工自己）
- `GET /api/users/technicians`（ADMIN）：维修工 + 在办单数（派单负载）
- 通知中心：`GET /api/notifications`、`/unread-count`、`POST /{id}/read`、`/read-all`；
  通知类型 SUBMITTED/ASSIGNED/REASSIGNED/ACCEPTED/COMPLETED/CLOSED/REJECTED/CANCELLED
- 页面：`admin.html`（KPI 看板 + 分类分布 + 高频故障 + 全部工单筛选）、
  `technician.html`（我的任务）、`notifications.html`（通知中心，全部已读）、
  所有页面顶部 🔔 未读数（common.js）
- `ticket.html` 动态操作区按 `allowedActions` 显示 派单/改派/接单/完工/确认/驳回/撤单 表单
- `scripts/smoke_dashboard.py` 40 项（看板↔列表逐项一致、overdue、负载、通知、高频）

### Changed
- `TicketDao` 的 count/findPage 增加 overdue 过滤参数
- 重新运行 `db/seed.sql`（时间相对 NOW()，让演示数据不过期）

## [v0.4.0] - 2026-12-26（D4）

### Added
- `state/TicketStateMachine`：6 状态 × 8 动作的**唯一**转换表 + 角色/归属校验 + `allowedActions`
- `TicketStateMachineTest`：48 种 (from, action) 全枚举 + 权限/归属/allowedActions（7 个 @Test）
- `POST /api/tickets/{id}/transitions`：ASSIGN / REASSIGN / ACCEPT / COMPLETE / CONFIRM / REJECT / CANCEL
- 乐观锁：`TicketDao` 六个条件 UPDATE（`WHERE id=? AND status=? AND version=?`），0 行 → 409 CONFLICT
- 每次流转同事务：ticket_event + notification（派单/改派/接单/完工/确认/驳回/撤单/提交 均有通知）
- `TicketDetailView.allowedActions`（前端按它渲染操作区）；`TransitionRequest` 入参 DTO
- `scripts/smoke_state_machine.py` 46 项（主流程/驳回返工/撤单/改派/并发接单 1 成功 1 409）
- 前端：ticket.html 动态操作面板、admin/technician 页面（与 D5 一起上线）

### Changed
- 详情接口返回值新增 `allowedActions`
- 创建工单时额外给管理员发 SUBMITTED 通知

## [v0.3.0] - 2026-12-24（D3）

### Added
- 报修单接口：`POST /api/tickets`（仅 STUDENT，201 + Location）、`GET /api/tickets`（按角色过滤；
  `status/categoryId/keyword/page/size`）、`GET /api/tickets/{id}`（详情含 events 时间线）
- `GET /api/categories`（登录可见）
- 后端：`Category`、`TicketView`、`TicketEventView`、`TicketDetailView`、`PageResult`；
  `CategoryDao`、`TicketDao`（联表姓名、角色范围、筛选分页）、`TicketEventDao`；
  `TicketService`（校验、单号 `R+日期-0001`、`due_at = created_at + 优先级 SLA`、SUBMIT 事件）；
  `CategoryService`、`TicketServlet`（`/api/tickets/*`）、`CategoryServlet`
- 学生端页面：`student.html`（我的报修 列表/筛选/分页）、`new-ticket.html`（新建报修）、
  `ticket.html`（详情 + 时间线）；`js/common.js`、`student.js`、`new-ticket.js`、`ticket.js`
- 登录后按角色跳转（学生 → `student.html`）
- `scripts/smoke_tickets.py`：26 项（401/403/404/400、角色范围、筛选分页、时间线、越权）
- 修复：学生列表空状态判断顺序导致的「暂无报修记录」不显示

## [v0.2.0] - 2026-12-24（D2）

### Added
- 会话接口：`POST /api/sessions`（登录 → 201 + `Set-Cookie`）、`GET /api/sessions/current`（200 / 401）、`DELETE /api/sessions/current`（204）
- 后端：`model/User`、`dao/UserDao`、`service/AuthService`（PBKDF2 校验 + 停用检查）、
  `dto/SessionUser`、`controller/BaseServlet`（统一异常出口 + requireLogin/requireRole）、
  `controller/SessionServlet`、`filter/EncodingFilter`（web.xml 注册）
- 前端：登录页 `index.html`、`css/app.css`、`js/api.js`（统一 fetch / 401 跳登录）、`js/login.js`、
  登录后 `home.html` + `js/home.js`（显示当前用户、退出）
- `scripts/smoke_auth.py`：22 项认证冒烟测试（5 个账号登录、401/400/405、退出失效）
- `GET /api/users[?role=]`：仅管理员（角色守卫 403 验证），返回用户列表（不含 password_hash）
- `SecurityHeadersFilter`：nosniff / X-Frame-Options DENY / Referrer-Policy / Permissions-Policy
- 登录时用户名不存在也做一次 dummy PBKDF2 校验（防用户名枚举时序）；Json 转义代理字符
- `docs/api.md`：会话接口 + 用户接口文档
- 登录后先 invalidate 旧 session 再建新 session（防会话固定）；会话 30 分钟超时

## [v0.1.0] - 2026-12-23（D1）

### Added
- 需求说明书 `docs/requirements.md`（角色 / 状态机 / 权限矩阵 / SLA）
- 架构文档 `docs/architecture.md`（分层 + 依赖规则 + 错误码 + 事务 + 并发）
- 数据库设计 `docs/database.md`，`db/init.sql`（6 张表）与 `db/seed.sql`（10 条工单覆盖 6 种状态）
- 4 条 ADR：分层、状态机+乐观锁、DTO 边界、不用框架
- Maven WAR 骨架（`finalName=repair-system`，Java 17）
- 工具类：Json / Db / Password（PBKDF2）/ TicketNo / Time
- 枚举：Role、TicketStatus、TicketAction、TicketPriority；异常：ApiException、DbException
- 健康检查 `GET /api/health`
- 单元测试：PasswordTest（散列/验证/加盐）
- 8 天计划 PROGRESS.md

### Fixed
- Tomcat 的 WebappClassLoader 下 `DriverManager` 找不到 MySQL 驱动（`No suitable driver found`）
  → `Db` 静态块显式 `Class.forName("com.mysql.cj.jdbc.Driver")`
- `/api/health` 增加 `dbConfigured` / `dbError` 诊断字段；建库后 `database` 已为 `UP`

### 备注
- D1 只搭骨架，业务接口从 D2 开始。
