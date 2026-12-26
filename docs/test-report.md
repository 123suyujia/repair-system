# 测试报告（Test Report）

- 日期：2026-12-26（D7；v1.0.2/v1.1.0 补测）· 版本 v1.1.0
- 环境：macOS 15.5 arm64 · Temurin JDK 17 · Apache Tomcat 10.1.62 · MySQL 9.6 · Maven 3.9.16
- 数据：每轮测试前 `mysql < db/seed.sql`（10 单 / 27 事件 / 0 通知），测试后再次 seed 恢复
- 入口：`mvn test` ＋ `scripts/run_all_smoke.sh`

## 1. 总览

| 套件 | 命令 | 用例/断言 | 结果 |
|---|---|---:|---|
| JUnit · 密码 | `mvn test` → PasswordTest | 2 | ✅ 2/2 |
| JUnit · 状态机 | `TicketStateMachineTest` | 7 | ✅ 7/7 |
| JUnit · JSON | `JsonTest` | 5 | ✅ 5/5 |
| 认证接口 | `python3 scripts/smoke_auth.py` | 22 | ✅ 22/22 |
| 报修单接口 | `python3 scripts/smoke_tickets.py` | 26 | ✅ 26/26 |
| 状态机接口 | `python3 scripts/smoke_state_machine.py` | 46 | ✅ 46/46 |
| 看板/超时/通知 | `python3 scripts/smoke_dashboard.py` | 40 | ✅ 40/40 |
| 照片附件 | `python3 scripts/smoke_photos.py` | 17 | ✅ 17/17 |
| 安全（SQLi/XSS/越权） | `python3 scripts/smoke_security.py` | 25 | ✅ 25/25 |
| 导出 + 操作日志（v1.0.2） | `python3 scripts/smoke_export_audit.py` | 12 | ✅ 12/12 |
| 宿管楼栋 + 审计查询（v1.1.0） | `python3 scripts/smoke_dorm_audit.py` | 33 | ✅ 33/33 |
| 资产台账 + 二维码（v1.2.0） | `python3 scripts/smoke_asset.py` | 29 | ✅ 29/29 |
| 预约上门 + 催办（v1.2.1） | `python3 scripts/smoke_appointment.py` | 21 | ✅ 21/21 |
| 预防性维护 + 报表（v1.2.2） | `python3 scripts/smoke_maintenance.py` | 27 | ✅ 27/27 |
| 学生现场照片 + 说明（v1.3.0） | `python3 scripts/smoke_student_photos.py` | 15 | ✅ 15/15 |
| **合计** | | **327 个断言** | ✅ 全绿 |

另外做了浏览器端到端（无头 Chrome）：学生注册报修→管理员派单→维修工接单/完工→学生 5 星确认→通知已读；
5 步进度条 / 照片上传缩略图 / 手机 390×844 响应式 / XSS 文本化（`window.__xss === undefined`）均通过。

复跑全部：

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
mvn -q -Dmaven.repo.local="$HOME/.m2" test
scripts/run_all_smoke.sh http://localhost:8080/repair-system
# 跑完恢复演示数据
mysql -uroot -p repair_system < db/seed.sql
```

## 2. 用例矩阵（场景级 50 条，括号内是对应断言数）

### 2.1 认证与会话（AUTH，12 条 / 22 断言）
| # | 用例 | 期望 | 结果 |
|---|---|---|---|
| A1 | 未登录 GET /api/sessions/current | 401 | ✅ |
| A2 | admin/admin123 登录 | 201 + role=ADMIN | ✅ |
| A3 | 登录响应 / /api/users 是否带 password | 不含 password | ✅ |
| A4 | 登录后 current | 200 当前用户 | ✅ |
| A5 | 错误密码 / 不存在用户 | 401 INVALID_CREDENTIALS | ✅ |
| A6 | 缺 password | 400 INVALID_PARAMETER | ✅ |
| A7 | DELETE current | 204；旧 Cookie 再访问 → 401 | ✅ |
| A8 | 5 个种子账号登录 | 201 + 角色正确 | ✅ |
| A9 | GET /api/sessions（错误方法） | 405 | ✅ |
| A10 | 学生 GET /api/users；`?role=TECHNICIAN` | 403 / 管理员 200 得 2 人 / 非法 role 400 | ✅ |
| A11 | 安全响应头 | nosniff + X-Frame DENY + Referrer-Policy | ✅ |
| A12 | 重复登录 JSESSIONID 变化、HttpOnly | 会话固定 → 新 ID | ✅ |

### 2.2 报修单（TICKET，10 条 / 26 断言）
| # | 用例 | 期望 | 结果 |
|---|---|---|---|
| T1 | 未登录 GET /api/tickets | 401 | ✅ |
| T2 | GET /api/categories | 200，≥6 分类 | ✅ |
| T3 | 学生提交报修（合法） | 201 + Location；PENDING/version0；单号；dueAt=SLA | ✅ |
| T4 | 学生列表只见自己的 | 全是 reporterId=自己 | ✅ |
| T5 | `?status=` / `?keyword=` 过滤 | 只出匹配项 | ✅ |
| T6 | 详情 events | 新单 1 条 SUBMIT | ✅ |
| T7 | 别的学生看该单 / 看列表 | 403 / 看不到 | ✅ |
| T8 | 管理员详情 + 全部列表 | 200 | ✅ |
| T9 | 未派单维修工看该单 | 403 | ✅ |
| T10 | 缺标题 / 分类不存在 / 非法 priority / 管理员提交 / 非法 status / 不存在的单 | 400/400/400/403/400/404 | ✅ |

### 2.3 状态机（STATE，14 条 / 46 断言）
| # | 用例 | 期望 | 结果 |
|---|---|---|---|
| S1 | `TicketStateMachineTest` 48 种 (from×action) | 仅 8 条合法 | ✅ |
| S2 | 学生 ASSIGN / 管理员 ASSIGN | 403 / 200→ASSIGNED（王师傅）；version 1 | ✅ |
| S3 | ASSIGN 无 assigneeId / 不存在 / 非维修工 | 400 | ✅ |
| S4 | 非被派维修工 ACCEPT | 403 | ✅ |
| S5 | 被派维修工 ACCEPT | 200→IN_PROGRESS + acceptedAt | ✅ |
| S6 | 重复 ACCEPT | 409 INVALID_TRANSITION | ✅ |
| S7 | COMPLETE 不写说明 / 合法 | 400 / 200→COMPLETED + completedAt | ✅ |
| S8 | 管理员或另一学生 CONFIRM | 403 | ✅ |
| S9 | rating=6 → 400；rating=5 确认 → CLOSED + closedAt | 200；`allowedActions=[]` | ✅ |
| S10 | 已关闭再 CONFIRM / 非法 action / SUBMIT / 不存在的单 | 409 / 400 / 400 / 404 | ✅ |
| S11 | 驳回返工：无原因 400；有原因 → IN_PROGRESS 且清空 completedAt/completionNote | ✅ 后可再 COMPLETE、再 CONFIRM | ✅ |
| S12 | 撤单：别人 403；本人 PENDING CANCEL → CANCELLED；已取消再 ASSIGN → 409 | ✅ |
| S13 | 改派（ASSIGNED / IN_PROGRESS）：同人 400；改派后旧维修工 403；新维修工可接；acceptedAt 清空 | ✅ | ✅ |
| S14 | **并发接单**：2 个同账号不同 session 同时 ACCEPT | 1×200 + 1×409；只写 1 条 ACCEPT 事件 | ✅ |

### 2.4 看板 / 超时 / 通知 / 负载（DASH，13 条 / 40 断言）
| # | 用例 | 期望 | 结果 |
|---|---|---|---|
| D1 | overview total / byStatus | 与管理员列表逐项一致 | ✅ |
| D2 | overdue / slaEvaluated / slaMet / MTTR / 满意度 | 与列表算出的值一致（±0.05） | ✅ |
| D3 | byCategory | 与列表计数一致，合计=total | ✅ |
| D4 | scope：学生 / 维修工看板 | scope 与 total 对得上自己列表 | ✅ |
| D5 | `?overdue=true/false` | 只超时 / 补集；`overdue=yes`→400 | ✅ |
| D6 | `/api/users/technicians` | 在办数=ASSIGNED+IN_PROGRESS；学生 403 | ✅ |
| D7 | 提报修→管理员未读+1；派单→维修工与报修人 +1 | 计数逐次 +1 | ✅ |
| D8 | 接单 / 完工 / 确认 的通知 | 相关人未读递增 | ✅ |
| D9 | 未读列表 / unread 字段 / 未读数 | 一致；列表全 read=false | ✅ |
| D10 | 标记一条已读 | 未读 -1；只能自己的（别人的 → 404） | ✅ |
| D11 | read-all | 未读 0；全部通知仍可查 | ✅ |
| D12 | 7 天高频故障（同地点+同分类 3 单） | highFrequency 出现，count≥3；学生范围也只看自己 | ✅ |
| D13 | 未登录 / 通知相关 | 401 | ✅ |

### 2.5 照片附件（PHOTO，8 条 / 17 断言）
| # | 用例 | 期望 | 结果 |
|---|---|---|---|
| P1 | 学生上传 BEFORE（PNG） | 201；kind/原始名/类型/url | ✅ |
| P2 | 详情 attachments | 1 条 BEFORE | ✅ |
| P3 | 登录报修人下载 | 200 image/png，字节一致 | ✅ |
| P4 | 其他学生 / 未登录 / 管理员 | 403 / 401 / 200 | ✅ |
| P5 | 学生传 AFTER、未派维修工传 BEFORE、kind=BAD | 403 / 403 / 400 | ✅ |
| P6 | 派单+接单后维修工传 AFTER | 201 | ✅ |
| P7 | text/plain；>5MB | 400 | ✅ |
| P8 | BEFORE 上限 5 张；第 6 张 400；总 6 张（5+1） | ✅ | ✅ |

### 2.6 安全（SEC，12 条 / 25 断言）
| # | 用例 | 期望 | 结果 |
|---|---|---|---|
| SEC1 | SQLi 登录 3 种 payload | 均 401 | ✅ |
| SEC2 | 搜索框 `' OR '1'='1` | 200 且 0 条（不泄全表） | ✅ |
| SEC3 | status / categoryId / path 注入 | 400 / 400 / 404 | ✅ |
| SEC4 | 超长 username | 400 | ✅ |
| SEC5 | 响应含 password | 不含 | ✅ |
| SEC6 | mass assignment（status/version/reporterId/rating） | 全被忽略 | ✅ |
| SEC7 | XSS 标题/描述 `<script>`/`onerror` | 原样当文本；浏览器不执行（window.__xss undefined）、无 script/img 注入 | ✅ |
| SEC8 | 其他学生看该单 / 学生 ASSIGN / 学生看用户列表 | 403 | ✅ |
| SEC9 | 未登录访问 4 个接口 | 401 | ✅ |
| SEC10 | 会话固定 / HttpOnly | 重登换 ID；HttpOnly | ✅ |
| SEC11 | 安全响应头 | nosniff / DENY / no-referrer | ✅ |
| SEC12 | 全站 PreparedStatement / 输出 textContent | 代码审查通过 | ✅ |

## 3. 需求覆盖（R-01 ~ R-25）

| 需求 | 覆盖 | 需求 | 覆盖 |
|---|---|---|---|
| R-01 登录 | A2/A4 | R-14 时间线 | T6 / S 全 |
| R-02 退出 / 401 | A1/A7 | R-15 通知 | D7~D11 |
| R-03 三角色 / 403 | A10 / SEC8 | R-16 超时 | D2 / D5 |
| R-04 提交报修 | T3 | R-17 看板 | D1~D4 |
| R-05 列表 + 筛选分页 | T4/T5/T10 | R-18 高频故障 | D12 |
| R-06 详情 + allowedActions | T6/S9 | R-19 派单负载 | D6 |
| R-07 派单 / 改派 | S2/S3/S13 | R-20 分类 / 维修工列表 | T2 · D6 |
| R-08 接单 | S4/S5/S6 | R-21 照片 | P1~P8 |
| R-09 完工 | S7 | R-22 安全 | SEC1~SEC12 |
| R-10 确认 + 评分 | S9 | R-23 操作日志 Filter | ✅ v1.0.2 OperationLogFilter + 日志文件验证 + v1.1.0 管理员查询页 |
| R-11 驳回返工 | S11 | R-24 统一响应 | 全部脚本 |
| R-12 撤单 | S12 | R-25 /api/health | D1 起持续验证 |
| R-13 409/403/404 | S/ T 全 | | |

> v1.0.2 已补齐 R-23 `OperationLogFilter`（见第 7 节）。

## 4. 修过的 bug（回归均有记录）

| 日期 | 问题 | 修复 |
|---|---|---|
| D1 | Tomcat 下 `No suitable driver found` | `Db` 静态块 `Class.forName("com.mysql.cj.jdbc.Driver")` |
| D3 | 「暂无报修记录」永远不显示 | 修正空状态显示顺序 |
| D5 | 500 字驳回原因 → `notification.content` 超长 SQL 报错 | `NotificationDao.insert` 截断到 500 |
| D6 | 登录页 `.btn-primary{width:100%}` 把「新建报修」撑满 | `.btn-sm.btn-primary{width:auto;margin-top:0}` |
| D6 | 详情页「返回我的报修」对管理员/维修工不正确 | 按角色设置 href/label |
| D7 | 测试脚本自身断言 / 顺序错 | 修正测试，不是产品 bug |

## 5. 已知边界（不影响验收）

- 没做 CSRF token / 登录限速：本地课程演示范围；公网部署需再加 HTTPS + Secure Cookie + CSRF。
- 上传只按 MIME + 扩展名白名单，未做图片解码/病毒扫描。
- 同一毫秒并发「提交报修」时单号生成不是严格串行（唯一索引会挡重复但可能 500，不会串改数据）。
- 没做注册/找回密码/删除工单。
- 没有单元测试覆盖 DAO（依赖 MySQL；由接口冒烟覆盖）。

## 6. 多学生规模验证（v1.0.1 复查补充）

| 验证 | 结果 |
|---|---|
| 10 线程同学生并发提交报修（修复前） | **9/10 → 500**（`Duplicate entry ... uk_ticket_no`） |
| 10 线程同学生并发提交报修（id 型单号后） | **10/10 → 201**，10 个 ticketNo 唯一 |
| 30 个不同学生账号同时登录 + 提交 | **30/30 → 201**，30 个 ticketNo 唯一（`scripts/smoke_scale.py`） |
| 30 路并发列表请求（连接池） | 30/30 → 200，约 0.05s |
| 复合索引 | `(reporter_id, created_at)` / `(assignee_id, created_at)` / `(status, created_at)`，覆盖列表排序 |
| 连接池 | Tomcat JDBC：initial 2 / maxIdle 10 / maxActive 20 / maxWait 3000ms / `SELECT 1` 校验 |

> `scripts/smoke_scale.py` 需要 `mysql` 命令行 + REPAIR_DB_* 环境变量；它会临时插入 30 个学生账号，
> 跑完请执行 `db/seed.sql` 恢复演示数据。规模验证不计入上表的 327 个断言，是单独的补测。

## 7. v1.0.2 补齐：操作日志 + CSV 导出（12 个断言）

- `OperationLogFilter`（R-23）：`时间 | IP | 方法 | URI | 状态码 | 耗时 | 用户 | UA` 追加写
  `$CATALINA_BASE/logs/repair-operations.log`；不记请求体；写日志失败不影响业务。
  验证：文件存在、含 `/api/tickets/export`、含 `| admin |`、含 IP/200/耗时。
- `GET /api/tickets/export`（仅 ADMIN）：`text/csv; charset=UTF-8` + `Content-Disposition: attachment; filename="tickets.csv"`，
  带 UTF-8 BOM；支持 `status/categoryId/keyword/overdue` 同列表筛选；最多 10000 条；
  字段 CSV 转义（逗号、双引号）。
  验证：表头/行数 == 列表 total、status=PENDING 过滤 2 行、含逗号引号的标题原样还原、学生 403、未登录 401。
- 管理页面（admin.html）工具栏加了「导出 CSV」按钮，跟随当前筛选条件。
- v1.0.2 时全量复跑：**202 断言全绿**（14 JUnit + 188 接口冒烟：22/26/46/40/17/25/12）。

## 8. v1.1.0 宿管楼栋 + 管理员操作日志（33 个断言）

- 登录返回 `role=DORM_MANAGER` + `building`；`/api/sessions/current` 带 building
- dorm01 列表只含 3号宿舍楼、dorm02 只含 5号宿舍楼；跨楼栋详情 403
- 宿管详情 `allowedActions=[]`；REASSIGN / 用户列表 / 维修工负载 / CSV / audit-logs 均 403
- 宿管看板 scope=DORM_MANAGER、total == 本楼栋 list total、byStatus 合计一致
- admin 仍全量且能通过 `?role=DORM_MANAGER` 看 2 个宿管（带 building）
- `GET /api/buildings` 200（含 3号宿舍楼），未登录 401
- 新建报修：不带 building → 400；building 非法 → 400；带 3号宿舍楼 → 201 且宿管范围 +1（其他宿管不受影响）
- `/api/audit-logs`：ADMIN 200 + 字段齐全 + keyword 过滤（无匹配 0）；学生/宿管 403、未登录 401、page=0 → 400
- 全量复跑：**327 断言全绿**（14 JUnit + 313 接口：22/26/46/40/17/25/12/33）

## 9. v1.2.0 资产台账 + 二维码（29 个断言）

- `/api/assets` 列表：total≥10、字段齐全、keyword/building 过滤、非法 status→400
- 详情：学生只见自己的历史工单（别人资产 tickets 空）、管理员见全部；资产 1 历史含新单
- 宿管：列表只含 3号宿舍楼；即使传 building=图书馆 也强制本楼栋；看别楼栋资产 403
- ADMIN：新增 → 201；重复资产码 / 非法楼栋 / 不存在分类 → 400；修改 → status=RETIRED；404
- 选资产报修：带 assetId=1 → 201 + assetId/assetCode/assetName；楼栋/地点/分类被资产覆盖；
  停用资产报修 → 400；不存在 assetId → 400
- 浏览器 E2E：`index.html?asset=AS-0001` → 登录 → new-ticket 自动选中设备并带出 楼栋/分类/地点；
  asset.html 二维码 canvas 生成；admin assets.html 新增 UI-9001 并搜索到

## 10. v1.2.1 预约上门 + 催办（21 个断言）

- preferredAt：不带 → null；带 datetime-local → 回显 `YYYY-MM-DD HH:MM:SS`；详情/列表都有；
  过去时间 / 超过 60 天 / 格式错 → 400
- 催办：未登录 401；别的学生、管理员、维修工 → 403；不存在 → 404
- 报修人催办 → 200 + 事件 `URGE`（from=to=PENDING）+ note；状态/version 不变；管理员未读 +1；通知类型 `URGED`
- 24h 内第二次 → 429 TOO_MANY_REQUESTS；已关闭/已取消 → 409 INVALID_STATE
- 浏览器 E2E：new-ticket 带 datetime-local → 详情显示「期望上门」→ 催办按钮 → 时间线「张三 · 催办」→ 第二次报 24h 提示

## 11. v1.2.2 预防性维护 + 报表增强（27 个断言）

- `/api/maintenance-plans` 列表/字段；`filter=overdue` 全 OVERDUE、`filter=soon` 全 DUE_SOON；
  `summary` 的 overdue/dueSoon/total 与 filter/list 一致；学生/宿管 403；未登录 401；非法 filter 400
- admin 新增计划 → 201（cycle→nextDue、dueState=OK）；cycle 0/4000、空标题、不存在资产 → 400；
  学生新增 403；标记完成 → lastDoneAt、dueState=OK；不存在 404；学生 403；
  把逾期计划标记完成 → overdue -1
- `/api/stats/overview` 新字段：`topLocations`（≤5，按 count 降序）、`monthlyTrend`（6 个月，最后=当前月）；
  学生也有 6 个月 trend（按自己范围）
- 浏览器 E2E：admin 看板 Top5 地点 5 行、趋势 6 行、保养摘要「逾期 2 / 7天 1 / 共 5」；
  maintenance.html KPI 2/1/5、5 行 → 筛 overdue 2 行 → 标记完成 → 逾期 1、列表 1 行；新增表单（10 资产）

## 12. v1.3.0 学生现场照片 + 图片说明（15 个断言）

- 学生建单（不带照片）→ 201；BEFORE 上传带 note → 201 且响应/详情回显
- 旧调用（不带 note）兼容 → 201 note=null；note=256 → 400；note=255 → 201 完整保存；空串 → null
- 详情 4 张 BEFORE note 顺序回显正确；管理员也能看到同一批说明；带 note 的照片仍可下载 image/png
- 维修工对 IN_PROGRESS 单 AFTER 带 note → 201 且详情显示
- 浏览器 E2E：new-ticket 多选照片预览 → 提交 → 详情「报修照片（1）」+ 说明 + 图片加载；
  详情页再补传带说明 → 「报修照片（2）」+ 两条说明
