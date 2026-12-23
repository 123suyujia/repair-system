# Changelog

## [v0.1.0] - 2026-12-23（D1）

### Added
- 需求说明书 `docs/requirements.md`（角色 / 状态机 / 权限矩阵 / SLA）
- 架构文档 `docs/architecture.md`（分层 + 依赖规则 + 错误码 + 事务 + 并发）
- 数据库设计 `docs/database.md`，`db/init.sql`（7 张表）与 `db/seed.sql`（10 条工单覆盖 6 种状态）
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
