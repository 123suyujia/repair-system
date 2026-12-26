-- ============================================================
-- v1.1.0 迁移：宿管楼栋数据范围（DORM_MANAGER）
-- 用法：mysql -uroot -p repair_system < db/migrations/v1.1.0.sql
-- 只加列/改 ENUM/回填；不动已有业务数据。执行前请先备份。
-- ============================================================
USE repair_system;

ALTER TABLE app_user
  ADD COLUMN building VARCHAR(40) NULL COMMENT '宿管管辖楼栋（DORM_MANAGER 用）' AFTER phone,
  MODIFY COLUMN role ENUM('STUDENT','TECHNICIAN','ADMIN','DORM_MANAGER') NOT NULL;

ALTER TABLE ticket
  ADD COLUMN building VARCHAR(40) NOT NULL DEFAULT '' COMMENT '楼栋/区域（宿管数据范围）' AFTER location,
  ADD KEY idx_ticket_building_created (building, created_at);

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

INSERT INTO app_user (username, password_hash, display_name, role, phone, enabled, building) VALUES
('dorm01', 'pbkdf2_sha256$120000$BJ4JdBmQTtuAjv8iQGBdjg==$fTGJw0PS10bm1/hbk4u97dvis0a0l4zXcp38KjMH85w=', '3号宿舍楼宿管', 'DORM_MANAGER', NULL, 1, '3号宿舍楼'),
('dorm02', 'pbkdf2_sha256$120000$BJ4JdBmQTtuAjv8iQGBdjg==$fTGJw0PS10bm1/hbk4u97dvis0a0l4zXcp38KjMH85w=', '5号宿舍楼宿管', 'DORM_MANAGER', NULL, 1, '5号宿舍楼');
