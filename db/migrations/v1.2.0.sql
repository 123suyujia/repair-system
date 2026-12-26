-- ============================================================
-- v1.2.0 迁移：资产台账 + 二维码扫码报修（asset 表 + ticket.asset_id）
-- 用法：mysql -uroot -p repair_system < db/migrations/v1.2.0.sql
-- 只加表/加列/回填；不动现有工单数据。执行前请先备份。
-- ============================================================
USE repair_system;

CREATE TABLE asset (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  code        VARCHAR(32)  NOT NULL COMMENT '资产码，如 AS-0001',
  name        VARCHAR(100) NOT NULL,
  category_id INT          NOT NULL,
  building    VARCHAR(40)  NOT NULL,
  location    VARCHAR(120) NOT NULL,
  status      ENUM('NORMAL','REPAIRING','RETIRED') NOT NULL DEFAULT 'NORMAL',
  note        VARCHAR(255) NULL,
  created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_asset_code (code),
  KEY idx_asset_building (building),
  KEY idx_asset_category (category_id),
  CONSTRAINT fk_asset_category FOREIGN KEY (category_id) REFERENCES category (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='设备/资产台账';

ALTER TABLE ticket
  ADD COLUMN asset_id BIGINT NULL COMMENT '关联资产（可空；选设备报修时填）' AFTER building,
  ADD KEY idx_ticket_asset (asset_id),
  ADD CONSTRAINT fk_ticket_asset FOREIGN KEY (asset_id) REFERENCES asset (id) ON DELETE SET NULL;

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

UPDATE ticket SET asset_id = id WHERE id BETWEEN 1 AND 10 AND asset_id IS NULL;
