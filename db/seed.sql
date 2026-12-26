-- ============================================================
-- 智慧校园公共设施报修与工单协同平台 · 演示种子数据（D1）
-- 7 个账号（5 个原演示账号 + 2 个宿管；密码在 SQL 中以 PBKDF2 散列存储，不是明文）：
--   admin / admin123         → 管理员 后勤管理员
--   tech01 / tech123         → 维修工 王师傅
--   tech02 / tech123         → 维修工 李师傅
--   20260001 / demo123       → 学生 张三
--   20260002 / demo456       → 学生 李四
--   dorm01 / dorm123         → 宿管 3号宿舍楼
--   dorm02 / dorm123         → 宿管 5号宿舍楼
-- 10 张工单覆盖 6 种状态，供页面和接口联调用。时间都相对 NOW()，随时可重新执行。
-- 用法：mysql -uroot -p repair_system < db/seed.sql
-- ============================================================

USE repair_system;
SET FOREIGN_KEY_CHECKS = 0;
TRUNCATE TABLE attachment;
TRUNCATE TABLE notification;
TRUNCATE TABLE ticket_event;
TRUNCATE TABLE ticket;
TRUNCATE TABLE maintenance_plan;
TRUNCATE TABLE asset;
TRUNCATE TABLE category;
TRUNCATE TABLE app_user;
SET FOREIGN_KEY_CHECKS = 1;

INSERT INTO app_user (id, username, password_hash, display_name, role, phone, enabled, building) VALUES
(1, 'admin',    'pbkdf2_sha256$120000$96c7RbdsyDSV3YuEnTvAmA==$6qWnFBYMEREow5gZtv4yihXceGam7glTDumfLGxlWh0=', '后勤管理员', 'ADMIN',      '13800000001', 1, NULL),
(2, 'tech01',   'pbkdf2_sha256$120000$BOK2fouOIIW6WGKX4xrixw==$/O9ISbmODyKv/SHL0mYlRwKpb/Bl4VT3TUkN8PWIXdg=',  '王师傅',     'TECHNICIAN', '13800000002', 1, NULL),
(3, 'tech02',   'pbkdf2_sha256$120000$BOK2fouOIIW6WGKX4xrixw==$/O9ISbmODyKv/SHL0mYlRwKpb/Bl4VT3TUkN8PWIXdg=',  '李师傅',     'TECHNICIAN', '13800000003', 1, NULL),
(4, '20260001', 'pbkdf2_sha256$120000$ffs4nfsGPlWhwQOFcaf6Lg==$b1m4X/IWOhwlv9GtTNXkXVG94FEBylvNULn6HsFMYEc=',  '张三',       'STUDENT',    '13800000004', 1, NULL),
(5, '20260002', 'pbkdf2_sha256$120000$cAevlV8i/ooaKKSUAbUVLw==$vMtFDXsjQHdT4Sb/VuZ7Xt9M760PakmS/r8KiWKYbno=',  '李四',       'STUDENT',    '13800000005', 1, NULL),
(6, 'dorm01', 'pbkdf2_sha256$120000$BJ4JdBmQTtuAjv8iQGBdjg==$fTGJw0PS10bm1/hbk4u97dvis0a0l4zXcp38KjMH85w=', '3号宿舍楼宿管', 'DORM_MANAGER', NULL, 1, '3号宿舍楼'),
(7, 'dorm02', 'pbkdf2_sha256$120000$BJ4JdBmQTtuAjv8iQGBdjg==$fTGJw0PS10bm1/hbk4u97dvis0a0l4zXcp38KjMH85w=', '5号宿舍楼宿管', 'DORM_MANAGER', NULL, 1, '5号宿舍楼');

INSERT INTO category (id, name, sort, active) VALUES
(1, '水电维修', 1, 1),
(2, '家具门窗', 2, 1),
(3, '空调设备', 3, 1),
(4, '网络多媒体', 4, 1),
(5, '照明', 5, 1),
(6, '其他', 6, 1);

-- 10 条演示资产（v1.2.0）：AS-0001…AS-0010，一一对应下面 10 张演示工单
INSERT INTO asset (id, code, name, category_id, building, location, status, note) VALUES
(1,  'AS-0001', '图书馆 2F 东侧洗手池水龙头',  1, '图书馆',   '图书馆 2F 东侧卫生间', 'NORMAL', NULL),
(2,  'AS-0002', '教学楼A 305 照明灯组',       5, '教学楼A', '教学楼A 305',         'NORMAL', NULL),
(3,  'AS-0003', '3号宿舍楼 1F 洗衣机',        1, '3号宿舍楼', '3号宿舍楼 1F 洗衣房', 'NORMAL', NULL),
(4,  'AS-0004', '体育馆篮球架',               2, '体育馆',   '体育馆',             'NORMAL', NULL),
(5,  'AS-0005', '科技楼 402 空调',            3, '科技楼',   '科技楼 402',         'NORMAL', NULL),
(6,  'AS-0006', '一教楼 201 投影仪',          4, '一教楼',   '一教楼 201',         'NORMAL', NULL),
(7,  'AS-0007', '5号宿舍楼 412 门锁',         2, '5号宿舍楼', '5号宿舍楼 412',     'NORMAL', NULL),
(8,  'AS-0008', '实验楼 B1 机房网络接口',     4, '实验楼',   '实验楼 B1 机房',     'NORMAL', NULL),
(9,  'AS-0009', '东门北侧路灯',               5, '东门',     '东门北侧路灯',       'NORMAL', NULL),
(10,'AS-0010', '二食堂门口排水口',             1, '二食堂',   '二食堂门口',         'NORMAL', NULL);



-- 预防性维护计划（v1.2.2）：2 条已逾期 / 1 条 7 天内到期 / 2 条正常
INSERT INTO maintenance_plan (id, asset_id, title, cycle_days, last_done_at, next_due_at, enabled) VALUES
(1, 5, '空调滤网清洗',            90,  DATE_SUB(NOW(), INTERVAL 80 DAY),  DATE_ADD(NOW(), INTERVAL 5 DAY), 1),
(2, 3, '洗衣机筒清洁',            30,  DATE_SUB(NOW(), INTERVAL 40 DAY),  DATE_SUB(NOW(), INTERVAL 10 DAY), 1),
(3, 8, '机房设备巡检',            180, DATE_SUB(NOW(), INTERVAL 200 DAY), DATE_SUB(NOW(), INTERVAL 20 DAY), 1),
(4, 9, '路灯巡检',                30,  DATE_SUB(NOW(), INTERVAL 10 DAY),  DATE_ADD(NOW(), INTERVAL 20 DAY), 1),
(5, 4, '篮球架螺丝紧固检查',        180, DATE_SUB(NOW(), INTERVAL 100 DAY), DATE_ADD(NOW(), INTERVAL 80 DAY), 1);

-- 10 张工单：PENDING x2 / ASSIGNED x2 / IN_PROGRESS x2 / COMPLETED x2 / CLOSED x1 / CANCELLED x1
INSERT INTO ticket
(id, ticket_no, title, description, category_id, location, reporter_id, assignee_id, priority, status, version,
 due_at, accepted_at, completed_at, closed_at, completion_note, rating, rating_comment, created_at)
VALUES
(1, 'R20261223-0001', '图书馆二楼卫生间水龙头漏水',
 '图书馆 2 楼东侧卫生间洗手池的水龙头一直滴水，关不紧，地面有点湿。',
 1, '图书馆 2F 东侧卫生间', 4, NULL, 'HIGH', 'PENDING', 0,
 DATE_ADD(DATE_SUB(NOW(), INTERVAL 30 HOUR), INTERVAL 24 HOUR), NULL, NULL, NULL, NULL, NULL, NULL,
 DATE_SUB(NOW(), INTERVAL 30 HOUR)),

(2, 'R20261223-0002', '教学楼A-305 一排灯不亮',
 '教学楼 A 305 靠窗的一排 3 盏灯都不亮，晚上自习看不清。',
 5, '教学楼A 305', 5, NULL, 'NORMAL', 'PENDING', 0,
 DATE_ADD(DATE_SUB(NOW(), INTERVAL 1 HOUR), INTERVAL 48 HOUR), NULL, NULL, NULL, NULL, NULL, NULL,
 DATE_SUB(NOW(), INTERVAL 1 HOUR)),

(3, 'R20261223-0003', '3号宿舍楼洗衣机排水管堵塞',
 '3 号楼一层洗衣房最里面那台洗衣机排水很慢，地上有积水。',
 1, '3号宿舍楼 1F 洗衣房', 4, 2, 'NORMAL', 'ASSIGNED', 1,
 DATE_ADD(DATE_SUB(NOW(), INTERVAL 5 HOUR), INTERVAL 48 HOUR), NULL, NULL, NULL, NULL, NULL, NULL,
 DATE_SUB(NOW(), INTERVAL 5 HOUR)),

(4, 'R20261223-0004', '体育馆篮球架螺丝松动',
 '体育馆东侧篮球架的篮板上螺栓松了，投篮时晃动明显，有安全隐患。',
 2, '体育馆', 5, 3, 'HIGH', 'ASSIGNED', 1,
 DATE_ADD(DATE_SUB(NOW(), INTERVAL 10 HOUR), INTERVAL 24 HOUR), NULL, NULL, NULL, NULL, NULL, NULL,
 DATE_SUB(NOW(), INTERVAL 10 HOUR)),

(5, 'R20261223-0005', '科技楼 402 空调不制冷',
 '科技楼 402 办公室的柜机空调开机后只吹风不制冷。',
 3, '科技楼 402', 4, 2, 'NORMAL', 'IN_PROGRESS', 2,
 DATE_ADD(DATE_SUB(NOW(), INTERVAL 20 HOUR), INTERVAL 48 HOUR),
 DATE_SUB(NOW(), INTERVAL 19 HOUR), NULL, NULL, NULL, NULL, NULL,
 DATE_SUB(NOW(), INTERVAL 20 HOUR)),

(6, 'R20261223-0006', '一教楼 201 投影仪无信号',
 '一教 201 多媒体教室投影仪接上电脑后显示“无信号”，马上有课。',
 4, '一教楼 201', 5, 3, 'URGENT', 'IN_PROGRESS', 2,
 DATE_ADD(DATE_SUB(NOW(), INTERVAL 3 HOUR), INTERVAL 4 HOUR),
 DATE_SUB(NOW(), INTERVAL 1 HOUR), NULL, NULL, NULL, NULL, NULL,
 DATE_SUB(NOW(), INTERVAL 3 HOUR)),

(7, 'R20261223-0007', '5号宿舍楼 412 门锁坏了',
 '5 号楼 412 宿舍门锁插钥匙转不动，需要更换锁芯。',
 2, '5号宿舍楼 412', 4, 2, 'HIGH', 'COMPLETED', 3,
 DATE_ADD(DATE_SUB(NOW(), INTERVAL 2 DAY), INTERVAL 24 HOUR),
 DATE_ADD(DATE_SUB(NOW(), INTERVAL 2 DAY), INTERVAL 1 HOUR),
 DATE_ADD(DATE_SUB(NOW(), INTERVAL 2 DAY), INTERVAL 10 HOUR),
 NULL, '已更换锁芯并加润滑油，开关正常。', NULL, NULL,
 DATE_SUB(NOW(), INTERVAL 2 DAY)),

(8, 'R20261223-0008', '实验楼 B1 网络接口松动',
 '实验楼 B1 机房 3 号工位的网口插上没反应，疑似松动。',
 4, '实验楼 B1 机房', 5, 3, 'NORMAL', 'COMPLETED', 3,
 DATE_ADD(DATE_SUB(NOW(), INTERVAL 3 DAY), INTERVAL 48 HOUR),
 DATE_ADD(DATE_SUB(NOW(), INTERVAL 3 DAY), INTERVAL 1 HOUR),
 DATE_ADD(DATE_SUB(NOW(), INTERVAL 3 DAY), INTERVAL 20 HOUR),
 NULL, '重做水晶头并更换网口模块，已测通。', NULL, NULL,
 DATE_SUB(NOW(), INTERVAL 3 DAY)),

(9, 'R20261223-0009', '东门路灯灯罩破损',
 '东门北侧第 2 盏路灯的灯罩裂了，晚上灯管裸露。',
 5, '东门北侧路灯', 4, 3, 'LOW', 'CLOSED', 4,
 DATE_ADD(DATE_SUB(NOW(), INTERVAL 6 DAY), INTERVAL 72 HOUR),
 DATE_ADD(DATE_SUB(NOW(), INTERVAL 6 DAY), INTERVAL 2 HOUR),
 DATE_ADD(DATE_SUB(NOW(), INTERVAL 6 DAY), INTERVAL 30 HOUR),
 DATE_ADD(DATE_SUB(NOW(), INTERVAL 6 DAY), INTERVAL 40 HOUR),
 '已更换灯罩并检查线路。', 5, '修得很快，师傅态度也好。',
 DATE_SUB(NOW(), INTERVAL 6 DAY)),

(10, 'R20261223-0010', '二食堂门口地面有积水（误报）',
 '二食堂门口地面积水，以为水管漏了，后来发现是下雨。',
 1, '二食堂门口', 5, NULL, 'LOW', 'CANCELLED', 1,
 DATE_ADD(DATE_SUB(NOW(), INTERVAL 5 DAY), INTERVAL 72 HOUR), NULL, NULL, NULL, NULL, NULL, NULL,
 DATE_SUB(NOW(), INTERVAL 5 DAY));

-- v1.1.0 楼栋回填（宿管数据范围；按 location 映射到 10 个楼栋/区域）
UPDATE ticket SET building = CASE location
  WHEN '图书馆 2F 东侧卫生间' THEN '图书馆'
  WHEN '教学楼A 305' THEN '教学楼A'
  WHEN '3号宿舍楼 1F 洗衣房' THEN '3号宿舍楼'
  WHEN '体育馆' THEN '体育馆'
  WHEN '科技楼 402' THEN '科技楼'
  WHEN '一教楼 201' THEN '一教楼'
  WHEN '5号宿舍楼 412' THEN '5号宿舍楼'
  WHEN '实验楼 B1 机房' THEN '实验楼'
  WHEN '东门北侧路灯' THEN '东门'
  WHEN '二食堂门口' THEN '二食堂'
  ELSE '其他' END
WHERE building = '';

-- v1.2.0：每张演示单关联对应资产
UPDATE ticket SET asset_id = id WHERE id BETWEEN 1 AND 10;

-- v1.2.1 两条演示预约时间（期望上门时间）
UPDATE ticket SET preferred_at = DATE_ADD(NOW(), INTERVAL 1 DAY) WHERE id IN (1, 2);

-- 时间线：每张单的流转记录（与上面状态一致）
INSERT INTO ticket_event (ticket_id, actor_id, action, from_status, to_status, note, created_at) VALUES
(1, 4, 'SUBMIT', NULL, 'PENDING', NULL, DATE_SUB(NOW(), INTERVAL 30 HOUR)),
(2, 5, 'SUBMIT', NULL, 'PENDING', NULL, DATE_SUB(NOW(), INTERVAL 1 HOUR)),
(3, 4, 'SUBMIT', NULL, 'PENDING', NULL, DATE_SUB(NOW(), INTERVAL 5 HOUR)),
(3, 1, 'ASSIGN', 'PENDING', 'ASSIGNED', '派给王师傅', DATE_ADD(DATE_SUB(NOW(), INTERVAL 5 HOUR), INTERVAL 1 HOUR)),
(4, 5, 'SUBMIT', NULL, 'PENDING', NULL, DATE_SUB(NOW(), INTERVAL 10 HOUR)),
(4, 1, 'ASSIGN', 'PENDING', 'ASSIGNED', '派给李师傅', DATE_ADD(DATE_SUB(NOW(), INTERVAL 10 HOUR), INTERVAL 1 HOUR)),
(5, 4, 'SUBMIT', NULL, 'PENDING', NULL, DATE_SUB(NOW(), INTERVAL 20 HOUR)),
(5, 1, 'ASSIGN', 'PENDING', 'ASSIGNED', '派给王师傅', DATE_SUB(NOW(), INTERVAL 1950 MINUTE)),
(5, 2, 'ACCEPT', 'ASSIGNED', 'IN_PROGRESS', '已联系报修人，下午过去', DATE_SUB(NOW(), INTERVAL 19 HOUR)),
(6, 5, 'SUBMIT', NULL, 'PENDING', NULL, DATE_SUB(NOW(), INTERVAL 3 HOUR)),
(6, 1, 'ASSIGN', 'PENDING', 'ASSIGNED', '紧急，派李师傅', DATE_SUB(NOW(), INTERVAL 150 MINUTE)),
(6, 3, 'ACCEPT', 'ASSIGNED', 'IN_PROGRESS', '已到现场检查', DATE_SUB(NOW(), INTERVAL 1 HOUR)),
(7, 4, 'SUBMIT', NULL, 'PENDING', NULL, DATE_SUB(NOW(), INTERVAL 2 DAY)),
(7, 1, 'ASSIGN', 'PENDING', 'ASSIGNED', '派给王师傅', DATE_ADD(DATE_SUB(NOW(), INTERVAL 2 DAY), INTERVAL 30 MINUTE)),
(7, 2, 'ACCEPT', 'ASSIGNED', 'IN_PROGRESS', NULL, DATE_ADD(DATE_SUB(NOW(), INTERVAL 2 DAY), INTERVAL 1 HOUR)),
(7, 2, 'COMPLETE', 'IN_PROGRESS', 'COMPLETED', '已更换锁芯并加润滑油，开关正常。', DATE_ADD(DATE_SUB(NOW(), INTERVAL 2 DAY), INTERVAL 10 HOUR)),
(8, 5, 'SUBMIT', NULL, 'PENDING', NULL, DATE_SUB(NOW(), INTERVAL 3 DAY)),
(8, 1, 'ASSIGN', 'PENDING', 'ASSIGNED', '派给李师傅', DATE_ADD(DATE_SUB(NOW(), INTERVAL 3 DAY), INTERVAL 20 MINUTE)),
(8, 3, 'ACCEPT', 'ASSIGNED', 'IN_PROGRESS', NULL, DATE_ADD(DATE_SUB(NOW(), INTERVAL 3 DAY), INTERVAL 1 HOUR)),
(8, 3, 'COMPLETE', 'IN_PROGRESS', 'COMPLETED', '重做水晶头并更换网口模块，已测通。', DATE_ADD(DATE_SUB(NOW(), INTERVAL 3 DAY), INTERVAL 20 HOUR)),
(9, 4, 'SUBMIT', NULL, 'PENDING', NULL, DATE_SUB(NOW(), INTERVAL 6 DAY)),
(9, 1, 'ASSIGN', 'PENDING', 'ASSIGNED', '派给李师傅', DATE_ADD(DATE_SUB(NOW(), INTERVAL 6 DAY), INTERVAL 15 MINUTE)),
(9, 3, 'ACCEPT', 'ASSIGNED', 'IN_PROGRESS', NULL, DATE_ADD(DATE_SUB(NOW(), INTERVAL 6 DAY), INTERVAL 2 HOUR)),
(9, 3, 'COMPLETE', 'IN_PROGRESS', 'COMPLETED', '已更换灯罩并检查线路。', DATE_ADD(DATE_SUB(NOW(), INTERVAL 6 DAY), INTERVAL 30 HOUR)),
(9, 4, 'CONFIRM', 'COMPLETED', 'CLOSED', '修好了，谢谢', DATE_ADD(DATE_SUB(NOW(), INTERVAL 6 DAY), INTERVAL 40 HOUR)),
(10, 5, 'SUBMIT', NULL, 'PENDING', NULL, DATE_SUB(NOW(), INTERVAL 5 DAY)),
(10, 5, 'CANCEL', 'PENDING', 'CANCELLED', '确认是下雨积水，误报，申请撤销', DATE_ADD(DATE_SUB(NOW(), INTERVAL 5 DAY), INTERVAL 1 HOUR));
