# Release Notes · v1.0.0（2026-12-26）

**智慧校园公共设施报修与工单协同平台** · 期末大作业命题 6 · 首个稳定版

## 这个版本包含什么

- 三种角色：学生 / 维修工 / 后勤管理员；登录、会话、PBKDF2 密码、角色守卫
- 报修单：提交、列表（角色范围 + 筛选 + 分页 + 超时）、详情
- 状态机：`PENDING → ASSIGNED → IN_PROGRESS → COMPLETED → CLOSED`（+ CANCELLED）
  8 个动作：ASSIGN / REASSIGN / ACCEPT / COMPLETE / CONFIRM / REJECT / CANCEL（+ SUBMIT）
- 乐观锁 `version`（并发接单 1 成功 1 409，只写一条事件）
- 每次流转同事务写 `ticket_event` 时间线 + 站内通知；通知中心（未读/已读/全部已读，🔔）
- 看板：总数、byStatus、超时、MTTR、SLA 达成率、满意度、分类分布、7 天高频故障、维修工负载
- 照片：BEFORE（报修人）/ AFTER（被派维修工），≤5MB、同类≤5 张，带权限下载
- 5 步进度条、三端界面（student / technician / admin）、响应式、7 张截图
- 190 个断言：14 JUnit + 176 接口冒烟（含 SQLi / XSS / 越权 / 会话固定 / 并发）
- OpenAPI 3.0.3、测试报告、5–8 分钟演示脚本、README 定稿

## 质量

| 项目 | 结果 |
|---|---|
| JUnit | 14/14 通过 |
| 接口冒烟 | 176/176 通过（6 个脚本，`scripts/run_all_smoke.sh` 一键） |
| 浏览器 E2E | 全流程通过（管理员→维修工→学生→通知） |
| 健康检查 `/api/health` | `version 1.0.0 · database UP` |

## 升级 / 兼容

无破坏性变更（首个正式版）。从 v0.9.0 到 v1.0.0 只改文档与版本号。

## 已知边界

CSRF/登录限速未做；上传白名单但无病毒扫描；极端并发下 ticketNo 生成未严格串行；
不支持注册/找回密码/删除附件/操作日志 Filter。详见 [docs/test-report.md](test-report.md) 第 5 节。

## 快速开始

```bash
mysql -uroot -p < db/init.sql && mysql -uroot -p repair_system < db/seed.sql
mvn clean package
cp target/repair-system.war ~/apps/apache-tomcat-10.1.62/webapps/
# 设置 REPAIR_DB_URL / REPAIR_DB_USER / REPAIR_DB_PASSWORD 后重启 Tomcat
```

演示账号：admin / admin123（管理员）· tech01 / tech123（维修工）· 20260001 / demo123（学生）
演示脚本：[docs/demo-script.md](demo-script.md) · 完整文档：[README.md](../README.md)
