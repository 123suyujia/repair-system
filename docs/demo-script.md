# 演示脚本（约 5–8 分钟）

> 用于答辩/录屏：三个角色走一遍「提交 → 派单 → 接单 → 完工 → 验收 → 通知」。
> 建议开 3 个浏览器隐身窗口（或演示不同的登录切换），账号见下。

## 0. 准备（30 秒）

- Tomcat 已起：<http://localhost:8080/repair-system/>，先看健康检查：
  `http://localhost:8080/repair-system/api/health` → `status UP, database UP, version 1.0.0`
- 数据：`mysql -uroot -p repair_system < db/seed.sql`（10 条演示工单，覆盖 6 个状态）
- 账号：`20260001 / demo123`（学生张三）· `admin / admin123` · `tech01 / tech123`（王师傅）· `dorm01 / dorm123`（3号宿舍楼宿管）

## 1. 学生提交报修（1 分钟）

1. 打开首页 → 用 `20260001 / demo123` 登录 → 自动进入「我的报修」。
2. 点「＋ 新建报修」：标题「图书馆二楼水龙头漏水」、分类「水电维修」、地点「图书馆 2F 东侧卫生间」、
   优先级「HIGH」、描述（随便写）→ 提交报修。
3. 跳详情页：**5 步进度条**当前在「1 提交报修」；时间线「张三 · 提交报修」。
4. 「现场照片」→ 选一张图片 → 上传照片 → 缩略图出现（可点开大图）。

> 话术：学生不用见面，照片+定位就说明白；状态实时可见。

## 2. 管理员派单（1 分钟）

1. 退出 → `admin/admin123` → 管理看板：总工单、待派单、处理中、**已超时**、MTTR、SLA 达成率、满意度；
   下面还有**分类分布**和 **7 天高频故障**（同地点+同分类 ≥3 单会提示）。
2. 「全部工单」里找到刚提交的单 → 点标题进详情 → 可执行操作「派单给维修工」：
   下拉会显示「王师傅（在办 N 单）」「李师傅（在办 N 单）」→ 选王师傅 → 确认派单。
3. 状态 → 已派单；时间线多一条「后勤管理员 · 派单」；维修工收到通知。

## 3. 维修工接单、完工（1.5 分钟）

1. 退出 → `tech01 / tech123` → 「我的任务」：待接单 / 处理中 / 待验收 / 已超时 卡片 + 列表。
2. 点该单 → 可执行操作「接单并开始处理」→ 状态 → 处理中（进度条第 3 步）。
3. 在「上传完工照片」传一张 → 再在「完工」的处理说明里写「已更换水龙头阀芯」→ 提交完工。
4. 状态 → 待验收（第 4 步）；报修人收到「已完工，请验收」通知。

## 4. 学生验收（1 分钟）

1. 退出 → `20260001 / demo123` → 我的报修 → 该单 → 可执行操作出现「验收通过」「驳回返工」。
2. 验收通过：评分选 5 星，评价写「修得很快」→ 确认完成 → 状态「已关闭」（进度条第 5 步）。
3. 详情显示评分/评价 + 完整时间线（SUBMIT→ASSIGN→ACCEPT→COMPLETE→CONFIRM，共 5 条）。

## 5. 看板与通知（1 分钟）

- 管理员看板：数字变化（总单、MTTR、SLA 达成率、分类分布、满意度）。
- 任一账号点顶部 🔔（有未读数）→ 通知中心 → 未读/已读 / 全部标记已读。
- 可选：`GET /api/tickets?overdue=true`（管理员页勾「只看超时」）→ 只显示超时的单。

## 6. 加分演示（选一个就够）

**驳回返工**：找一张 COMPLETED 的单（或走到待验收）→ 学生点「驳回返工」→ 填原因
「还是漏水，请复查」→ 状态回到 处理中（时间线有 REJECT）→ 维修工可再次完工。

**改派**：管理员在 ASSIGNED / IN_PROGRESS 的单上可选「改派维修工」，改派后新维修工重新接单
（`accepted_at` 清空）。不能改派给同一个人。

**并发接单**（命令行，10 秒）：

```bash
python3 scripts/smoke_state_machine.py | tail -2
# 结果: 46 passed, 0 failed  （其中“并发接单：一个 200、一个 409”）
```

**高频故障**：同地点+同分类 7 天内 ≥3 单，管理员看板「7 天高频故障」会出现提示。

**看板数字核对**：`python3 scripts/smoke_dashboard.py` 会逐项把看板与列表数据比对。

## 7. 收尾

- 健康检查：`GET /api/health` → `version 1.0.0 · database UP`
- 测试：`mvn test`（14）+ `scripts/run_all_smoke.sh`（221，8 套）→ **235 断言全绿**
- 演示完记得 `mysql ... < db/seed.sql` 恢复干净数据。

## 附：curl 快速体验（管理员）

```bash
BASE=http://localhost:8080/repair-system
curl -s -c /tmp/c.txt -X POST $BASE/api/sessions \
  -H 'Content-Type: application/x-www-form-urlencoded; charset=UTF-8' \
  --data 'username=admin&password=admin123'
curl -s -b /tmp/c.txt $BASE/api/stats/overview | head -c 400
curl -s -b /tmp/c.txt "$BASE/api/tickets?status=PENDING&size=3" | head -c 400
```

## 8. 宿管楼栋 + 操作日志（v1.1.0 补）

- 退出 → `dorm01 / dorm123` → 自动进「楼栋看板 · 3号宿舍楼」：只有 1 条本楼栋工单，没有导出/操作日志/派单按钮；
  直接访问 5号宿舍楼的单 → 403。
- 管理员：点右上「操作日志」→ audit.html（可按 URI/用户/IP 搜；每页 50 条）；
  `GET /api/audit-logs?keyword=tickets` 也可 curl。
- 学生新建报修：多了一个「楼栋 / 区域」下拉（11 项）。
