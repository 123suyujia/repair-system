# 8 天计划 / 进度（v3，2026-12-23 起）

| 天 | 日期 | 主题 | 版本 | 状态 |
|---|---|---|---|---|
| D1 | 12-23 | 需求+架构+建表+骨架 | v0.1.0 | ✅ |
| D2 | 12-24 | 登录/会话/角色守卫 | v0.2.0 | ⬜ |
| D3 | 12-25 | 报修单：提交/列表/详情 | v0.3.0 | ⬜ |
| D4 | 12-26 | 状态机核心（派单/接单/完工/确认） | v0.4.0 | ⬜ |
| D5 | 12-27 | 超时/看板/通知/高频故障 | v0.5.0 | ⬜ |
| D6 | 12-28 | 照片上传 + 三端界面 | v0.6.0 | ⬜ |
| D7 | 12-29 | 测试 + 文档 + 修 bug | v0.9.0 | ⬜ |
| D8 | 12-30 | 发布（README/CHANGELOG/Release） | v1.0.0 | ⬜ |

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
