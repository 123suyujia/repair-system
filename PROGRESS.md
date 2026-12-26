# 8 天计划 / 进度（v3，2026-12-23 起）

| 天 | 日期 | 主题 | 版本 | 状态 |
|---|---|---|---|---|
| D1 | 12-23 | 需求+架构+建表+骨架 | v0.1.0 | ✅ |
| D2 | 12-24 | 登录/会话/角色守卫 | v0.2.0 | ✅ |
| D3 | 12-25 | 报修单：提交/列表/详情 | v0.3.0 | ✅ |
| D4 | 12-26 | 状态机核心（派单/接单/完工/确认） | v0.4.0 | ✅ |
| D5 | 12-27 | 超时/看板/通知/高频故障 | v0.5.0 | ✅ |
| D6 | 12-28 | 照片上传 + 三端界面 | v0.6.0 | ✅ |
| D7 | 12-29 | 测试 + 文档 + 修 bug | v0.9.0 | ✅ |
| D8 | 12-30 | 发布（README/CHANGELOG/Release） | v1.0.0 | ✅ |

## D1 交付清单

- [x] docs/requirements.md
- [x] docs/architecture.md + 4 条 ADR
- [x] docs/database.md
- [x] db/init.sql（7 表）+ db/seed.sql（10 单）
- [x] pom.xml + 包骨架 + `/api/health`
- [x] Json / Db / Password / TicketNo / Time、枚举、异常
- [x] PasswordTest
- [x] README / CHANGELOG
- [x] mvn clean package 通过
- [x] git init + 提交 + tag v0.1.0

## D2 交付清单（2026-12-24）

- [x] POST /api/sessions（201 + Set-Cookie）、GET/DELETE /api/sessions/current
- [x] User / UserDao / AuthService（PBKDF2 验证、停用检查）
- [x] BaseServlet（统一异常 + requireLogin / requireRole）、EncodingFilter
- [x] SessionUser（不含 password_hash）
- [x] 登录页 index.html + css/app.css + js/api.js + js/login.js
- [x] 登录后 home.html + js/home.js（当前用户、退出）
- [x] scripts/smoke_auth.py — 22/22 通过；浏览器登录流程通过
- [x] docs/api.md、README、CHANGELOG
- [x] tag v0.2.0

## D3 交付清单（2026-12-24，和 D2 同一天压缩完成）

- [x] POST /api/tickets（学生，201 + Location；单号/ due_at / SUBMIT 事件）
- [x] GET /api/tickets（角色范围 + status/categoryId/keyword/page/size）
- [x] GET /api/tickets/{id}（详情 + events 时间线；403/404）
- [x] GET /api/categories
- [x] Category/Ticket/Event/DTO：CategoryDao、TicketDao、TicketEventDao、TicketService、CategoryService
- [x] 学生端 student.html / new-ticket.html / ticket.html
- [x] 26 项接口冒烟全过；浏览器流程：登录→列表→新建→提交→详情
- [x] docs/api.md + README/CHANGELOG
- [x] tag v0.3.0

## D4 交付清单（2026-12-26）

- [x] TicketStateMachine（8 条合法迁移）+ TicketStateMachineTest（48 组合 + 权限/归属/allowedActions）
- [x] POST /api/tickets/{id}/transitions（ASSIGN/REASSIGN/ACCEPT/COMPLETE/CONFIRM/REJECT/CANCEL）
- [x] 乐观锁 UPDATE ... WHERE id=? AND status=? AND version=? → 0 行 → 409 CONFLICT
- [x] 每次流转：ticket_event + notification + 对应字段（accepted/completed/closed/completion_note/rating）
- [x] allowedActions 放进详情；ticket.html 动态操作面板
- [x] smoke_state_machine.py 46/46（含并发接单 1 成功 1 409）
- [x] tag v0.4.0

## D5 交付清单（2026-12-26，和 D4 同一天）

- [x] GET /api/tickets?overdue=true|false + 「已超时」徽标
- [x] GET /api/stats/overview（总数/byStatus/overdue/MTTR/SLA 达成率/满意度/分类分布）
- [x] 7 天高频故障（同地点+同分类 ≥3 单）
- [x] GET /api/users/technicians（在办单数）
- [x] 通知中心 API + notifications.html + 铃铛未读数
- [x] admin.html 看板 + technician.html 我的任务 + ticket.html 操作区
- [x] smoke_dashboard.py 40/40；浏览器 E2E 全流程通过
- [x] tag v0.5.0

## D6 交付清单（2026-12-26，提前完成）

- [x] POST /api/tickets/{id}/attachments（multipart，BEFORE/AFTER 权限与状态规则）
- [x] GET /api/attachments/{id}（登录 + 同详情权限；inline 图片）
- [x] Attachment 模型/DAO/Service/Servlet、AttachmentView、detail.attachments
- [x] 5 步进度条、照片墙、上传控件；按角色返回链接
- [x] 响应式 CSS；修 .btn-sm.btn-primary 被全宽规则撑满的 bug
- [x] docs/screenshots/ 7 张（含手机 390×844）
- [x] scripts/smoke_photos.py 17/17
- [x] tag v0.6.0

## D7 交付清单（2026-12-26，提前完成）

- [x] docs/openapi.yaml（OpenAPI 3.0.3，16 paths / 15 schemas）
- [x] docs/test-report.md（50 场景用例、190 断言、R-01~R-25 覆盖）
- [x] scripts/smoke_security.py（25 项：SQLi / XSS / mass assignment / 会话固定 / 越权）
- [x] scripts/run_all_smoke.sh、JsonTest（5）
- [x] 全量回归：JUnit 14 + 冒烟 176 = 190 全绿
- [x] XSS 浏览器验证通过
- [x] tag v0.9.0

## D8 交付清单（2026-12-26，提前完成）

- [x] README 定稿（亮点 / 截图 / 快速开始 / 文档索引 / 版本历史 / 边界）
- [x] docs/demo-script.md（5–8 分钟演示脚本）
- [x] docs/release-notes-v1.0.0.md
- [x] CHANGELOG v1.0.0
- [x] 版本 1.0.0 · 构建 · 部署 · health 验证
- [x] tag v1.0.0

**全部 D1–D8 已于 2026-12-26 完成**（原计划到 12/30，提前 4 天收尾）。

## 发布后复查 · v1.0.1（2026-12-26）

- [x] 10 线程并发提交原为 9/10 500 → 改 id 型 ticketNo 后 10/10 201 唯一
- [x] 30 个不同学生账号同时登录+提交 → 30/30 201，单号唯一（scripts/smoke_scale.py）
- [x] DB 改 Tomcat JDBC 连接池（maxActive 20, maxWait 3s, SELECT 1 校验）+ DbPoolListener
- [x] 3 个复合索引（reporter/assignee/status + created_at）
- [x] 30 路并发列表 200（0.05s）
- [x] tag v1.0.1

## 对标真实系统复查 · v1.0.2（2026-12-26）

- [x] OperationLogFilter（R-23）：写 repair-operations.log，不记 body
- [x] GET /api/tickets/export（ADMIN，CSV+BOM，筛选/转义，10000 行）
- [x] admin.html「导出 CSV」按钮跟随筛选
- [x] scripts/smoke_export_audit.py 12 项
- [x] 202 断言全绿
- [x] tag v1.0.2

## 按抖音视频补齐 · v1.1.0（2026-12-26）

- [x] DORM_MANAGER 宿管（只读）+ app_user.building + ticket.building + 索引 + 迁移脚本
- [x] 宿管列表/详情/看板只含本楼栋；跨楼栋 403；allowedActions=[]
- [x] `/api/buildings` + 新建楼栋下拉 + 详情楼栋
- [x] `/api/audit-logs`（ADMIN）+ audit.html 操作日志页
- [x] smoke_dorm_audit.py 33 项；全量 235 断言
- [x] tag v1.1.0

## 12/27 v1.2.0 · 资产台账 + 二维码

- [x] asset 表 + ticket.asset_id + 迁移 db/migrations/v1.2.0.sql（seed 10 资产 AS-0001…AS-0010）
- [x] /api/assets 列表/详情 + ADMIN 新增/修改（宿管本楼栋只读；历史工单按人可见）
- [x] 选资产报修（自动带出 楼栋/分类/地点；停用资产不能报修）
- [x] assets.html / asset.html（二维码 vendor qrcodejs）+ new-ticket 设备下拉 + 登录 ?asset 预填
- [x] smoke_asset.py 29 项；全量 264 断言
- [x] tag v1.2.0

## 12/28 v1.2.1 · 预约上门时段 + 催办

- [x] ticket.preferred_at + 迁移 db/migrations/v1.2.1.sql（seed 1、2 号单有预约示例）
- [x] preferredAt 输入（datetime-local，可选，> now 且 ≤60 天）、详情/列表显示
- [x] POST /api/tickets/{id}/urge（报修人、未结束、24h 一次）+ URGE 事件 + 通知管理员
- [x] ticket.js 催办按钮 + 时间线，修 URGE 的 from→to 箭头显示
- [x] smoke_appointment.py 21 项；全量 285 断言
- [x] tag v1.2.1

## 12/29 v1.2.2 · 预防性维护 + 报表增强

- [x] maintenance_plan 表 + 迁移 db/migrations/v1.2.2.sql + seed 5 条（2 逾期 / 1 条 7 天内到期 / 2 正常）
- [x] /api/maintenance-plans（list/filter）、/summary、POST 新增、POST /{id}/done
- [x] maintenance.html：KPI、列表、筛选、新增计划、标记完成
- [x] StatsOverview.topLocations（Top5）+ monthlyTrend（6 个月）
- [x] admin 看板：Top5 地点 / 6 个月趋势 / 保养提醒卡；入口
- [x] smoke_maintenance.py 27 项；全量 312 断言
- [x] tag v1.2.2

## v1.3.0 · 学生现场照片 + 图片说明

- [x] attachment.note + 迁移 db/migrations/v1.3.0.sql + AttachmentView.note
- [x] AttachmentService.upload 接 note（可选 ≤255）；TicketServlet multipart 读 note
- [x] new-ticket：多选照片 + 缩略预览 + 图片说明 + 建单后逐张 BEFORE 上传（失败不丢单）
- [x] ticket 详情：照片下显示说明；补充报修照片带说明输入；photoError 提示
- [x] student 首页提示
- [x] smoke_student_photos.py 15 项；全量 327 断言
- [x] tag v1.3.0
