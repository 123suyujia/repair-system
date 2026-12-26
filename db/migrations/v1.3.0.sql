-- ============================================================
-- v1.3.0 迁移：图片说明（attachment.note）
-- 用法：mysql -uroot -p repair_system < db/migrations/v1.3.0.sql
-- 只加一列；已有照片 note 为 NULL。执行前请先备份。
-- ============================================================
USE repair_system;

ALTER TABLE attachment
  ADD COLUMN note VARCHAR(255) NULL COMMENT '图片说明（哪里坏 / 怎么看）' AFTER content_type;
