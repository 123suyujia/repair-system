# 智慧校园公共设施报修与工单协同平台

> 期末大作业 · 命题 6 —— 从「设施坏了」到「修好验收」，把校园报修搬上线。

![Java](https://img.shields.io/badge/Java-17-orange)
![Servlet](https://img.shields.io/badge/Servlet-6.0-blue)
![MySQL](https://img.shields.io/badge/MySQL-9.6-4479A1)
![Maven](https://img.shields.io/badge/Maven-3.9-C71A36)
![Tests](https://img.shields.io/badge/tests-327%20passing-brightgreen)
![Version](https://img.shields.io/badge/version-v1.3.0-blue)

![登录页](docs/screenshots/01-login.png)

## 这是什么

一个**不依赖任何框架**的校园报修与工单协同系统：学生提交报修 → 管理员派单 → 维修工接单/完工 →
报修人验收（可评分或驳回返工）。四种角色、六种状态、八个动作，全程可追溯（时间线 + 站内通知）。

| 角色 | 能做什么 |
|---|---|
| STUDENT 学生 / 报修人 | 提交报修、看自己的单、上传报修照片、确认关闭（1–5 星+评价）、驳回返工、撤销未派单的报修 |
| TECHNICIAN 维修工 | 看派给自己的任务、接单、填处理说明 + 上传完工照片、完工 |
| ADMIN 后勤管理员 | 派单 / 改派（看维修工在办数）、看全部工单、看板（KPI / 分类 / 高频故障）、用户列表、分类、通知、操作日志、CSV 导出 |
| DORM_MANAGER 宿管 | **只看自己楼栋**的工单 / 看板（只读，不能流转、不能看用户/导出/审计） |

**状态机**：`PENDING → ASSIGNED → IN_PROGRESS → COMPLETED → CLOSED`（另 `CANCELLED`）  
**SLA**：URGENT 4h / HIGH 24h / NORMAL 48h / LOW 72h → `due_at`；超时 = `due_at < now` 且未关闭/取消  
**并发**：每次状态流转 `UPDATE ... WHERE id=? AND status=? AND version=?`，0 行 → 409（乐观锁）

## 亮点

- **状态机只有一张表**：`TicketStateMachine`（6 状态 × 8 动作 + 角色/归属校验），非法流转 409，越权 403；
  详情返回 `allowedActions` —— 前端按钮由它决定，不会出现「按了才知道不行」。
- **完整闭环**：派单 / 改派 / 接单 / 完工 / 确认 / 驳回 / 撤单，每次流转同事务写 `ticket_event` + 站内通知。
- **看板**：MTTR、SLA 达成率、满意度、分类分布、**7 天同地点同分类 ≥3 单的高频故障**；
  **派单时显示维修工在办单数**（负载）；超时筛选。
- **照片**：BEFORE 报修照片（报修人）/ AFTER 完工照片（被派维修工），≤5MB、同类≤5 张、带权限下载。**v1.3.0** 新建报修可直接传现场照片（多选预览）+ 图片说明 `note`（≤255）；详情页图片下方显示说明。
- **通知中心**：未读 / 已读 / 全部已读，顶部 🔔 未读数（登录后所有页面都有）。
- **不引框架/CDN**：Jakarta Servlet 6 + 手写 JDBC DAO + 原生 HTML/CSS/JS；PBKDF2 密码。
- **可测**：14 个 JUnit + 313 个接口断言（327 全绿），并有 OpenAPI 3.0.3 规格和测试报告。
- **多学生规模**：Tomcat JDBC 连接池（maxActive 20）+ 3 个复合索引；30 个不同学生同时提交 30/30 成功、单号唯一。
- **宿管楼栋隔离**：DORM_MANAGER 只读、只看 `ticket.building = 自己的 building`；管理员仍全量；`/api/buildings` 楼栋下拉。
- **资产台账 + 二维码**：`asset` 表（AS-0001…）+ `ticket.asset_id` + `/api/assets`；`asset.html` 出二维码，扫码 → `index.html?asset=AS-0001` → 登录 → 新建报修自动带出设备/楼栋/分类/地点。
- **预约 + 催办**：新建报修可选期望上门时间；报修人对未结束工单可催办（24h 一次）→ 时间线 + 通知管理员。
- **预防性维护 + 报表**：`maintenance_plan` 周期保养（到期/逾期提醒 + 标记完成）；看板加 Top5 高发地点、近 6 个月趋势。
- **管理员操作日志**：`/api/audit-logs` + `audit.html`（keyword/分页）读 `repair-operations.log`。
- **可运营**：操作日志 Filter（R-23）写 `$CATALINA_BASE/logs/repair-operations.log`；管理员 CSV 导出（跟随筛选）。

| 学生「我的报修」 | 管理员看板 |
|---|---|
| ![学生列表](docs/screenshots/02-student-list.png) | ![看板](docs/screenshots/06-admin-dashboard.png) |

更多截图（详情进度条+照片 / 通知 / 手机 / 维修工任务）在 [docs/screenshots/](docs/screenshots/)。

## 技术栈与分层

| 层 | 选型 |
|---|---|
| 语言 / 构建 | Java 17 · Maven 3.9 · WAR（`finalName=repair-system`） |
| Web | Tomcat 10.1.62 · Jakarta Servlet 6.0（`@WebServlet`） · Filter |
| 数据 | MySQL 9.6 · mysql-connector-j 9.6.0 · 手写 JDBC DAO · 8 张表 |
| 前端 | 原生 HTML + CSS + JavaScript（fetch）· 响应式 · 无 CDN |
| 会话 / 密码 | HttpSession + JSESSIONID · PBKDF2WithHmacSHA256 |

**依赖铁律**：`controller → service → dao → model`（只向下）；SQL 只在 `dao/`；状态只由 `state/TicketStateMachine` 决定；
service 不 import Servlet；错误统一 `ApiException` → `BaseServlet` 的 JSON 出口；写操作统一 `Db.inTransaction`。

```
src/main/java/edu/repair/
├── controller/  SessionServlet · TicketServlet · AttachmentServlet · CategoryServlet
│                StatsServlet · NotificationServlet · UserServlet · TechnicianServlet · HealthServlet
├── service/     AuthService · TicketService · AttachmentService · CategoryService · StatsService
│                NotificationService · UserService
├── state/       TicketStatus · TicketAction · TicketPriority · TicketStateMachine
├── dao/         UserDao · TicketDao · TicketEventDao · CategoryDao · AttachmentDao
│                NotificationDao · StatsDao
├── dto/ · model/ · exception/ · filter/ · util/
```

更细的说明见 [docs/architecture.md](docs/architecture.md)、[docs/adr/](docs/adr/)。

## 快速开始

### 0. 前置

- JDK 17、Maven 3.9、Tomcat 10.1（Servlet 6）、MySQL 8+（本机 9.6）
- 一个 `repair_system` 数据库 + 一个对该库有权限的账号（示例 `repair_app`）

```sql
CREATE DATABASE IF NOT EXISTS repair_system DEFAULT CHARACTER SET utf8mb4;
CREATE USER IF NOT EXISTS 'repair_app'@'localhost' IDENTIFIED BY 'repair123';
GRANT SELECT,INSERT,UPDATE,DELETE,REFERENCES,INDEX,ALTER,CREATE,DROP ON repair_system.* TO 'repair_app'@'localhost';
```

### 1. 建表 + 演示数据（会重建表，仅首次/重置用）

```bash
mysql -uroot -p < db/init.sql
mysql -uroot -p repair_system < db/seed.sql
# 已有旧库升级 v1.1.0（加 building 列 / DORM_MANAGER / 回填）
mysql -uroot -p repair_system < db/migrations/v1.1.0.sql
mysql -uroot -p repair_system < db/migrations/v1.2.0.sql
```

### 2. 环境变量（Tomcat 的 `bin/setenv.sh`）

```sh
export REPAIR_DB_URL='jdbc:mysql://localhost:3306/repair_system?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai'
export REPAIR_DB_USER='repair_app'
export REPAIR_DB_PASSWORD='repair123'
# 可选：照片目录；默认 $CATALINA_BASE/repair-uploads
# export REPAIR_UPLOAD_DIR='/path/to/repair-uploads'
```

### 3. 构建 + 部署

```bash
mvn clean package                     # → target/repair-system.war  （运行 14 个 JUnit）
cp target/repair-system.war ~/apps/apache-tomcat-10.1.62/webapps/
~/apps/apache-tomcat-10.1.62/bin/shutdown.sh
~/apps/apache-tomcat-10.1.62/bin/startup.sh
```

打开 <http://localhost:8080/repair-system/> · 健康检查 <http://localhost:8080/repair-system/api/health>

### 4. 演示账号

| 用户名 | 密码 | 角色 | 姓名 |
|---|---|---|---|
| admin | admin123 | ADMIN | 后勤管理员 |
| tech01 | tech123 | TECHNICIAN | 王师傅 |
| tech02 | tech123 | TECHNICIAN | 李师傅 |
| 20260001 | demo123 | STUDENT | 张三 |
| 20260002 | demo456 | STUDENT | 李四 |
| dorm01 | dorm123 | DORM_MANAGER | 3号宿舍楼宿管 |
| dorm02 | dorm123 | DORM_MANAGER | 5号宿舍楼宿管 |

### 5. 页面

| 页面 | 说明 |
|---|---|
| `index.html` | 登录页（登录后按角色自动跳转） |
| `student.html` | 学生「我的报修」：筛选 / 搜索 / 分页 |
| `new-ticket.html` | 新建报修 |
| `ticket.html?id=` | 工单详情：5 步进度条 + 时间线 + 照片 + 动态操作区 |
| `technician.html` | 维修工「我的任务」 |
| `admin.html` | 管理看板 + 全部工单 |
| `notifications.html` | 通知中心（🔔 未读数） |
| `audit.html` | 操作日志（仅管理员；keyword 搜索/分页） |
| `assets.html` / `asset.html` | 资产台账（ADMIN 新增/编辑；宿管只读本楼栋）/ 资产详情 + 二维码 + 历史工单 |
| `maintenance.html` | 预防性维护（ADMIN）：逾期/7 天内到期、新增计划、标记完成 |

> 走一遍完整流程可见 [docs/demo-script.md](docs/demo-script.md)（5–8 分钟演示脚本，含话术与 curl 例子）。

## 测试

```bash
mvn test
scripts/run_all_smoke.sh http://localhost:8080/repair-system
mysql -uroot -p repair_system < db/seed.sql     # 冒烟会写测试数据，跑完重新 seed
```

- **JUnit 14**：`TicketStateMachineTest`（48 种 from×action 全枚举）· `JsonTest` · `PasswordTest`
- **接口冒烟 313（12 套）**：认证 22 / 报修单 26 / 状态机 46 / 看板 40 / 照片 17 / 安全 25 / 导出审计 12 / 宿管审计 33 / 资产 29 / 预约催办 21 / 保养 27 / 学生照片 15
- **合计 327 个断言全绿**；浏览器 E2E：管理员派单 → 维修工接单/完工 → 学生 5 星确认 → 通知已读
- 详见 [docs/test-report.md](docs/test-report.md)；接口规格见 [docs/openapi.yaml](docs/openapi.yaml)（24 paths / 22 schemas）

## 目录

```
repair-system/
├── pom.xml · README.md · CHANGELOG.md · PROGRESS.md
├── db/init.sql · db/seed.sql
├── docs/  requirements · architecture · database · api.md · openapi.yaml
│           test-report · demo-script · release-notes · adr/ · screenshots/
├── scripts/ smoke_auth · smoke_tickets · smoke_state_machine · smoke_dashboard
│            smoke_photos · smoke_security · run_all_smoke.sh
└── src/
    ├── main/java/edu/repair/{controller,service,state,dao,dto,model,exception,filter,util}
    ├── main/webapp/{*.html, css/, js/, WEB-INF/web.xml}
    └── test/java/edu/repair/{state,util}
```

## 文档

| 文档 | 说明 |
|---|---|
| [docs/requirements.md](docs/requirements.md) | 需求、角色、状态机、权限矩阵、SLA、验收 |
| [docs/architecture.md](docs/architecture.md) | 分层、依赖铁律、错误码、事务、并发、过滤器 |
| [docs/database.md](docs/database.md) | 8 张表、索引、种子数据、D4/资产/保养字段约定 |
| [docs/api.md](docs/api.md) | 接口文档（手写，含所有错误码/示例） |
| [docs/openapi.yaml](docs/openapi.yaml) | OpenAPI 3.0.3 |
| [docs/test-report.md](docs/test-report.md) | 测试报告、50 场景矩阵、需求覆盖、已知边界 |
| [docs/demo-script.md](docs/demo-script.md) | 5–8 分钟演示脚本 |
| [docs/release-notes-v1.0.0.md](docs/release-notes-v1.0.0.md) | v1.0.0 发布说明 |
| [docs/adr/](docs/adr/) | 4 条架构决策记录 |
| [CHANGELOG.md](CHANGELOG.md) · [PROGRESS.md](PROGRESS.md) | 版本变更 · D1–D8 进度 |

## 版本

| 版本 | 内容 |
|---|---|
| v0.1.0 | 需求 / 架构文档、6 张表 + seed、Maven 骨架、`/api/health` |
| v0.2.0 | 登录 / 会话 / 角色守卫 / 登录页 |
| v0.3.0 | 报修单提交 / 列表 / 详情 / 分类 / 学生端 |
| v0.4.0 | 状态机核心（8 条迁移）、乐观锁、事件 + 通知、allowedActions |
| v0.5.0 | 超时、KPI 看板、高频故障、派单负载、通知中心、三端界面 |
| v0.6.0 | 照片上传/下载、5 步进度条、响应式、截图 |
| v0.9.0 | OpenAPI、测试报告、安全冒烟、JsonTest、全量回归 |
| **v1.0.0** | **README 定稿、Release notes、演示脚本、最终部署** |
| v1.0.1 | 多学生规模复查：id 型并发安全单号、连接池、复合索引、30 学生并发验证 |
| v1.0.2 | 对标真实系统的加性补齐：OperationLogFilter（R-23）+ 管理员 CSV 导出（含筛选/转义） |
| v1.1.0 | 宿管 + 楼栋数据范围（只读）、`/api/buildings`、管理员 `/api/audit-logs` + audit.html |
| v1.1.1 | 登录页列出 7 个演示账号，点一下自动填入 |
| v1.2.0 | 资产台账（7 张表）+ 二维码扫码报修 + 资产历史工单 + 宿管按楼栋看资产 |
| v1.2.1 | 预约上门时段（preferred_at）+ 催办（24h 一次，URGE 时间线 + 通知管理员） |
| v1.2.2 | 预防性维护（maintenance_plan、逾期/即将到期、标记完成）+ Top5 地点 + 近 6 个月趋势 |
| v1.3.0 | 学生新建报修直接传现场照片（多选预览）+ 图片说明（attachment.note）+ 详情页补充上传说明 |

## 已知边界

- 没做 CSRF token / 登录限速（本地课程演示；公网部署需 HTTPS + Secure Cookie + CSRF）。
- 上传按 MIME/扩展名白名单，未做病毒扫描。
- 不做注册 / 找回密码 / 附件删除。
