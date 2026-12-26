-- ============================================================
-- v1.2.2 迁移：预防性维护计划（maintenance_plan）
-- 用法：mysql -uroot -p repair_system < db/migrations/v1.2.2.sql
-- 只加表 + 演示计划；不动现有表。执行前请先备份。
-- ============================================================
USE repair_system;

CREATE TABLE maintenance_plan (
  id           BIGINT       NOT NULL AUTO_INCREMENT,
  asset_id     BIGINT       NOT NULL,
  title        VARCHAR(100) NOT NULL,
  cycle_days   INT          NOT NULL,
  last_done_at DATETIME     NULL,
  next_due_at  DATETIME     NULL,
  enabled      TINYINT(1)   NOT NULL DEFAULT 1,
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_mp_asset (asset_id),
  KEY idx_mp_due (next_due_at),
  CONSTRAINT fk_mp_asset FOREIGN KEY (asset_id) REFERENCES asset (id) ON DELETE CASCADE,
  CONSTRAINT ck_mp_cycle CHECK (cycle_days BETWEEN 1 AND 3650)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='预防性维护计划';

INSERT INTO maintenance_plan (id, asset_id, title, cycle_days, last_done_at, next_due_at, enabled) VALUES
(1, 5, '空调滤网清洗',            90,  DATE_SUB(NOW(), INTERVAL 80 DAY),  DATE_ADD(NOW(), INTERVAL 5 DAY), 1),
(2, 3, '洗衣机筒清洁',            30,  DATE_SUB(NOW(), INTERVAL 40 DAY),  DATE_SUB(NOW(), INTERVAL 10 DAY), 1),
(3, 8, '机房设备巡检',            180, DATE_SUB(NOW(), INTERVAL 200 DAY), DATE_SUB(NOW(), INTERVAL 20 DAY), 1),
(4, 9, '路灯巡检',                30,  DATE_SUB(NOW(), INTERVAL 10 DAY),  DATE_ADD(NOW(), INTERVAL 20 DAY), 1),
(5, 4, '篮球架螺丝紧固检查',        180, DATE_SUB(NOW(), INTERVAL 100 DAY), DATE_ADD(NOW(), INTERVAL 80 DAY), 1);
