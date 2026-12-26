# 数据库设计（Database）

**数据库**：`repair_system`（MySQL 9.6，utf8mb4 / utf8mb4_unicode_ci）
**脚本**：`db/init.sql`（建库建表）· `db/seed.sql`（演示数据）
**连接配置**：环境变量 `REPAIR_DB_URL` / `REPAIR_DB_USER` / `REPAIR_DB_PASSWORD`
（`jdbc:mysql://localhost:3306/repair_system?...`）

## 表一览（8 张）

| 表 | 做什么 | 关键点 |
|---|---|---|
| `app_user` | 用户（学生/维修工/管理员） | `username` 唯一；`password_hash` 是 PBKDF2；`role` 枚举 |
| `category` | 报修分类 | 水电维修 / 家具门窗 / 空调设备 / 网络多媒体 / 照明 / 其他 |
| `ticket` | 报修工单（核心） | `status` 6 态；`version` 乐观锁；`due_at` SLA；`rating` 1–5 |
| `ticket_event` | 时间线：每次流转一条 | `action` / `from_status` / `to_status` / `actor_id` / `note` |
| `notification` | 站内通知 | `is_read` 未读标记 |
| `attachment` | 报修/完工照片（D6） | `kind`: BEFORE / AFTER；`stored_name` 随机文件名；v1.3.0 加 `note` 图片说明 |
| `asset` | 设备 / 资产台账（v1.2.0） | `code` 唯一（AS-0001…）；`building`；`status` NORMAL/REPAIRING/RETIRED；`ticket.asset_id` 可空外键 |
| `maintenance_plan` | 预防性维护计划（v1.2.2） | `asset_id` FK；`cycle_days`；`last_done_at`；`next_due_at`；`enabled` |

## ticket 状态字段

`PENDING（待派单） → ASSIGNED（已派单） → IN_PROGRESS（处理中） → COMPLETED（待验收） → CLOSED（已关闭）`；
另有 `CANCELLED（已取消）`。

时间字段：`created_at`, `due_at`, `accepted_at`, `completed_at`, `closed_at`, `updated_at`。

## 为什么有 version

每次状态变化用 `UPDATE ticket SET ..., version=version+1 WHERE id=? AND status=? AND version=?`。
如果 `affectedRows==0`，说明别人先改了 → 返回 409。防止两个维修工同时接单、重复点按钮。

## 索引

- `ticket`: `uk_ticket_no(ticket_no)`、`idx_ticket_status`、`idx_ticket_reporter`、
  `idx_ticket_assignee`、`idx_ticket_created`、`idx_ticket_due`
- D8 规模复查新增：`idx_ticket_reporter_created(reporter_id, created_at)`、
  `idx_ticket_assignee_created(assignee_id, created_at)`、`idx_ticket_status_created(status, created_at)`
  （覆盖「我的报修 / 我的任务 / 按状态」列表的 `ORDER BY created_at DESC`）
- ticketNo 规则（v1.0.1 起）：先用唯一临时串插入拿自增 id → 写 `R<日期>-<id 补零>`
  （如 `R20261226-0011`）。用 id 生成 → 并发提交不会撞唯一键。
- `ticket_event`: `idx_event_ticket(ticket_id, created_at)`
- `notification`: `idx_notification_user(user_id, is_read)`
- `attachment`: `idx_attachment_ticket(ticket_id, kind)`

## 演示账号（seed.sql 中存的是 PBKDF2 散列）

| 用户名 | 密码 | 角色 | 姓名 |
|---|---|---|---|
| admin | admin123 | ADMIN | 后勤管理员 |
| tech01 | tech123 | TECHNICIAN | 王师傅 |
| tech02 | tech123 | TECHNICIAN | 李师傅 |
| 20260001 | demo123 | STUDENT | 张三 |
| 20260002 | demo456 | STUDENT | 李四 |

## 种子工单（10 条，覆盖 6 种状态）

| id | 状态 | 优先级 | 说明 |
|---|---|---|---|
| 1 | PENDING | HIGH | 图书馆水龙头漏水（已超时，`created_at` 30h 前，`due_at` 24h） |
| 2 | PENDING | NORMAL | 教学楼 A305 灯不亮 |
| 3 | ASSIGNED | NORMAL | 3 号宿舍楼洗衣机排水堵（tech01） |
| 4 | ASSIGNED | HIGH | 体育馆篮球架螺丝松动（tech02） |
| 5 | IN_PROGRESS | NORMAL | 科技楼 402 空调不制冷（tech01） |
| 6 | IN_PROGRESS | URGENT | 一教楼 201 投影仪无信号（tech02） |
| 7 | COMPLETED | HIGH | 5 号宿舍楼 412 门锁坏了（tech01） |
| 8 | COMPLETED | NORMAL | 实验楼 B1 网络接口松动（tech02） |
| 9 | CLOSED | LOW | 东门路灯灯罩破损（已评 5 星） |
| 10 | CANCELLED | LOW | 二食堂门口积水（误报） |

时间均用 `NOW() ± INTERVAL` 写，随时重跑 `seed.sql` 都能得到当天的演示数据。

## D4 状态流转时的字段约定

| 动作 | 写的字段 |
|---|---|
| ASSIGN / REASSIGN | `status=ASSIGNED, assignee_id=新工, accepted_at=NULL, version+1` |
| ACCEPT | `status=IN_PROGRESS, accepted_at=NOW(), version+1` |
| COMPLETE | `status=COMPLETED, completed_at=NOW(), completion_note=note, version+1` |
| CONFIRM | `status=CLOSED, closed_at=NOW(), rating, rating_comment, version+1` |
| REJECT | `status=IN_PROGRESS, completed_at=NULL, completion_note=NULL, version+1` |
| CANCEL | `status=CANCELLED, closed_at=NOW(), version+1` |

- 每次流转以 `WHERE id=? AND status=? AND version=?` 做条件更新；0 行 → 409 `CONFLICT`。
- 同一事务内写 `ticket_event`（from→to）和 `notification`。
- 另有 D4 起写入的通知类型：SUBMITTED、ASSIGNED、REASSIGNED、ACCEPTED、COMPLETED、CLOSED、REJECTED、CANCELLED。

## v1.1.0 宿管楼栋字段

- `app_user.building VARCHAR(40) NULL` —— 宿管管辖的楼栋（仅 DORM_MANAGER 有值）
- `app_user.role` ENUM 增加 `DORM_MANAGER`（宿管，只读）
- `ticket.building VARCHAR(40) NOT NULL DEFAULT ''` —— 工单所属楼栋/区域；新建报修必选
- 索引 `idx_ticket_building_created (building, created_at)` —— 宿管「本楼栋列表」按时间排序
- 楼栋枚举（BuildingService，一处维护）：图书馆 / 教学楼A / 3号宿舍楼 / 体育馆 / 科技楼 /
  一教楼 / 5号宿舍楼 / 实验楼 / 东门 / 二食堂 / 其他
- 迁移：`db/migrations/v1.1.0.sql`（ALTER + 回填 + 2 个宿管账号 `dorm01`/`dorm02`，密码 dorm123）

## v1.2.0 资产台账

- `asset`：id · code(唯一) · name · category_id(FK) · building · location ·
  status ENUM('NORMAL','REPAIRING','RETIRED') · note · created_at
- `ticket.asset_id BIGINT NULL`（FK → asset.id ON DELETE SET NULL）+ `idx_ticket_asset`
- 一个资产可有多个工单（历史）；`ticket.asset_id` 可空（不选设备也能报修）
- 选资产时，`TicketService.create` 用资产上的 分类/楼栋/地点 覆盖表单值
- 迁移：`db/migrations/v1.2.0.sql`；seed 有 10 个演示资产 AS-0001…AS-0010 对应 10 张单

## v1.2.1 预约 / 催办

- `ticket.preferred_at DATETIME NULL` —— 期望上门时间（新建报修可选，datetime-local；必须晚于现在、≤60 天）
- `ticket_event.action` 已有 varchar(20)，新增 `URGE` 事件（from_status = to_status = 当前状态；不改状态/version）
- `notification.type` 新增 `URGED`（催办 → 通知 ADMIN）
- 迁移：`db/migrations/v1.2.1.sql`

## v1.2.2 预防性维护

- `maintenance_plan`：id · asset_id(FK ON DELETE CASCADE) · title · cycle_days(1–3650) ·
  last_done_at NULL · next_due_at NULL · enabled · created_at
- `dueState`（SQL 计算）：`next_due_at < NOW()` → OVERDUE；`<= NOW()+7 天` → DUE_SOON；否则 OK
- 标记完成：`last_done_at=NOW()`，`next_due_at = DATE_ADD(NOW(), INTERVAL cycle_days DAY)`
- 索引：idx_mp_asset、idx_mp_due；迁移 `db/migrations/v1.2.2.sql`
- 看板新字段：`topLocations`（当前 scope 内 Top5 地点，按工单数）、`monthlyTrend`（近 6 个月逐月，含 0 月）

## v1.3.0 图片说明

- `attachment.note VARCHAR(255) NULL`（迁移 `db/migrations/v1.3.0.sql`）
- 学生新建报修可多选上传现场照片（BEFORE，≤5 张 / 每张 ≤5MB / jpg·png·webp·gif）并填一句说明；
  详情页「补充报修照片」也可以带 `note`
- `AttachmentView` 新增 `note` 字段（null 或文字）；旧照片 note 为 NULL
