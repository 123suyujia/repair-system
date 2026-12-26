-- ============================================================
-- v1.2.1 迁移：预约上门时段 + 催办
-- 用法：mysql -uroot -p repair_system < db/migrations/v1.2.1.sql
-- 只加一列；不动已有数据。执行前请先备份。
-- ============================================================
USE repair_system;

ALTER TABLE ticket
  ADD COLUMN preferred_at DATETIME NULL COMMENT '期望上门时间（报修人预约）' AFTER due_at;

-- 两条演示预约时间
UPDATE ticket SET preferred_at = DATE_ADD(NOW(), INTERVAL 1 DAY) WHERE id IN (1, 2) AND preferred_at IS NULL;
