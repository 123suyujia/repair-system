# 智慧校园公共设施报修与工单协同平台

> 命题 6：从「设施坏了」到「修好验收」，把校园报修搬上线。

![Java](https://img.shields.io/badge/Java-17-orange)
![Servlet](https://img.shields.io/badge/Servlet-6.0-blue)
![MySQL](https://img.shields.io/badge/MySQL-9.6-4479A1)
![Maven](https://img.shields.io/badge/Maven-3.9-C71A36)
![Status](https://img.shields.io/badge/version-v0.9.0-lightgrey)

**当前进度：D7 · v0.9.0 · 测试与文档（190 断言全绿）**（完整 8 天计划见 [PROGRESS.md](PROGRESS.md)）

## 这个系统做什么

| 角色 | 能做什么 |
|---|---|
| 学生 / 报修人 | 提交报修、看进度、确认关闭或驳回返工、评分 |
| 维修工 | 接单、处理、填完工说明 |
| 后勤管理员 | 派单/改派、看全部、分类管理、统计看板 |

**状态机**：`PENDING → ASSIGNED → IN_PROGRESS → COMPLETED → CLOSED`（另有 `CANCELLED`）  
**SLA**：URGENT 4h / HIGH 24h / NORMAL 48h / LOW 72h

**已实现（D2）**：登录 `POST /api/sessions`、当前用户 `GET /api/sessions/current`、退出 `DELETE /api/sessions/current`；登录页 + 工作台占位页；Cookie 会话；`GET /api/users`（仅管理员）；安全响应头；`scripts/smoke_auth.py` 22 项冒烟测试全过。

详细需求：[docs/requirements.md](docs/requirements.md) ·
架构：[docs/architecture.md](docs/architecture.md) ·
数据库：[docs/database.md](docs/database.md)

## 快速开始

### 1. 建库 + 演示数据

```bash
mysql -uroot -p < db/init.sql
mysql -uroot -p repair_system < db/seed.sql
```

### 2. 配置环境变量（Tomcat 的 `bin/setenv.sh` 里加）

```sh
export REPAIR_DB_URL='jdbc:mysql://localhost:3306/repair_system?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai'
export REPAIR_DB_USER='repair_app'
export REPAIR_DB_PASSWORD='你的密码'
```

### 3. 构建 + 部署

```bash
mvn clean package
cp target/repair-system.war  ~/apps/apache-tomcat-10.1.62/webapps/
~/apps/apache-tomcat-10.1.62/bin/shutdown.sh
~/apps/apache-tomcat-10.1.62/bin/startup.sh
```

打开 <http://localhost:8080/repair-system/>，健康检查：
<http://localhost:8080/repair-system/api/health>

### 4. 演示账号

| 用户名 | 密码 | 角色 |
|---|---|---|
| admin | admin123 | 管理员 |
| tech01 | tech123 | 维修工（王师傅） |
| tech02 | tech123 | 维修工（李师傅） |
| 20260001 | demo123 | 学生（张三） |
| 20260002 | demo456 | 学生（李四） |

## 目录

```
repair-system/
├── pom.xml · README.md · CHANGELOG.md · PROGRESS.md
├── db/init.sql · db/seed.sql
├── docs/             requirements · architecture · database · adr/
└── src/main/
    ├── java/edu/repair/{controller,service,dao,model,dto,state,exception,filter,util}/
    └── webapp/
```

## 文档索引

| 文档 | 说明 |
|---|---|
| [docs/requirements.md](docs/requirements.md) | 需求、角色、状态机、权限矩阵、验收 |
| [docs/architecture.md](docs/architecture.md) | 分层、依赖规则、错误码、事务、并发 |
| [docs/database.md](docs/database.md) | 6 张表、索引、种子数据 |
| [docs/api.md](docs/api.md) | 接口文档（手写，D2 起） |
| [docs/openapi.yaml](docs/openapi.yaml) | OpenAPI 3.0.3 规格（16 paths / 15 schemas） |
| [docs/test-report.md](docs/test-report.md) | 测试报告：50 场景 / 190 断言 / 需求覆盖 |
| [docs/adr/](docs/adr/) | 4 条架构决策记录 |
| [CHANGELOG.md](CHANGELOG.md) | 版本变更 |
| [PROGRESS.md](PROGRESS.md) | 8 天计划 / 进度 |

## 版本

| 版本 | 日期 | 内容 |
|---|---|---|
| v0.1.0 | 2026-12-23 | 需求/架构文档、6 张表 + seed、Maven 骨架、`/api/health` |
| v0.2.0 | 2026-12-24 | 会话接口（登录/当前用户/退出）、PBKDF2 校验、BaseServlet、登录页 + 工作台占位页、认证冒烟测试 |
| v0.3.0 | 2026-12-24 | 报修单提交/列表/详情、分类、学生端三页（我的报修/新建报修/详情）、26 项接口冒烟测试 |
| v0.4.0 | 2026-12-26 | 状态机（8 条迁移）、/transitions、乐观锁、事件+通知、allowedActions；46 项状态机冒烟 |
| v0.5.0 | 2026-12-26 | 超时筛选、KPI 看板（MTTR/SLA/满意度/分类分布/高频故障）、维修工负载、通知中心、三端界面 |
| v0.6.0 | 2026-12-26 | 照片上传（BEFORE/AFTER）+ 带权限下载、5 步进度条、响应式、7 张截图 |
| v0.9.0 | 2026-12-26 | OpenAPI 3.0.3、test-report（50 场景/190 断言）、安全冒烟 25 项、JsonTest、run_all_smoke |

**已实现（D3）**：`POST /api/tickets`（学生提交，201 + Location）、`GET /api/tickets`（列表，按角色过滤 + status/categoryId/keyword/page/size）、`GET /api/tickets/{id}`（详情 + events 时间线）、`GET /api/categories`；学生端页面 `student.html` / `new-ticket.html` / `ticket.html`；`scripts/smoke_tickets.py` 26 项全过。

**已实现（D4）**：`POST /api/tickets/{id}/transitions` 统一状态流转（派单/改派/接单/完工/确认/驳回/撤单）、`TicketStateMachine` 唯一转换表、乐观锁 `version`、每次流转写时间线+通知、详情返回 `allowedActions`；`scripts/smoke_state_machine.py` 46 项（含并发接单 1 成功 1 409）。

**已实现（D5）**：`GET /api/tickets?overdue=true`、`GET /api/stats/overview`（MTTR / SLA 达成率 / 满意度 / 分类分布 / 7 天高频故障）、`GET /api/users/technicians`（在办负载）、通知中心（列表/未读数/已读）、🔔 铃铛；页面 `admin.html`（看板）、`technician.html`（我的任务）、`notifications.html`；`scripts/smoke_dashboard.py` 40 项全过。

**已实现（D6）**：`POST /api/tickets/{id}/attachments` 照片上传（multipart，BEFORE 仅报修人 / AFTER 仅被派维修工，≤5MB、≤5 张、jpg/png/webp/gif）、`GET /api/attachments/{id}` 带权限下载；详情 `attachments` + 5 步进度条 + 照片墙；按角色返回链接；移动端适配；截图见 [docs/screenshots/](docs/screenshots/)。`scripts/smoke_photos.py` 17 项全过。

**已实现（D7）**：`docs/openapi.yaml`、`docs/test-report.md`、`scripts/smoke_security.py`（25 项：SQLi/XSS/mass assignment/会话固定/越权）、`scripts/run_all_smoke.sh`、`JsonTest`。**190 个断言全绿**（JUnit 14 + 接口冒烟 176）。
