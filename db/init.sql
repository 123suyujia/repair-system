-- ============================================================
-- 智慧校园公共设施报修与工单协同平台 · 数据库建表脚本（D1）
-- 数据库：repair_system   字符集：utf8mb4
-- 用法：mysql -uroot -p < db/init.sql
-- ============================================================

CREATE DATABASE IF NOT EXISTS repair_system
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_unicode_ci;
USE repair_system;

SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS attachment;
DROP TABLE IF EXISTS notification;
DROP TABLE IF EXISTS ticket_event;
DROP TABLE IF EXISTS ticket;
DROP TABLE IF EXISTS maintenance_plan;
DROP TABLE IF EXISTS asset;
DROP TABLE IF EXISTS category;
DROP TABLE IF EXISTS app_user;
SET FOREIGN_KEY_CHECKS = 1;

-- 用户（3 种角色：STUDENT / TECHNICIAN / ADMIN）；密码只存 PBKDF2 散列
CREATE TABLE app_user (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  username      VARCHAR(32)  NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  display_name  VARCHAR(50)  NOT NULL,
  role          ENUM('STUDENT','TECHNICIAN','ADMIN','DORM_MANAGER') NOT NULL,
  phone         VARCHAR(20)  NULL,
  building      VARCHAR(40)  NULL COMMENT '宿管管辖楼栋（DORM_MANAGER 用）',
  enabled       TINYINT(1)   NOT NULL DEFAULT 1,
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户';

-- 报修分类（水电、门窗、空调、网络多媒体、照明、其他）
CREATE TABLE category (
  id     INT         NOT NULL AUTO_INCREMENT,
  name   VARCHAR(50) NOT NULL,
  sort   INT         NOT NULL DEFAULT 0,
  active TINYINT(1)  NOT NULL DEFAULT 1,
  PRIMARY KEY (id),
  UNIQUE KEY uk_category_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='报修分类';

-- 设备 / 资产台账（v1.2.0）：一台设备有资产码，可贴二维码扫码报修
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

-- 预防性维护计划（v1.2.2）：周期保养；next_due_at <= NOW() 即逾期，7 天内到期提醒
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


-- 报修工单
-- status 六状态：PENDING -> ASSIGNED -> IN_PROGRESS -> COMPLETED -> CLOSED；另有 CANCELLED
-- version 乐观锁：每次状态变化 version+1；UPDATE ... WHERE id=? AND status=? AND version=?
-- due_at  SLA 到期时间：created_at + 优先级对应小时数（URGENT 4h / HIGH 24h / NORMAL 48h / LOW 72h）
CREATE TABLE ticket (
  id               BIGINT       NOT NULL AUTO_INCREMENT,
  ticket_no        VARCHAR(24)  NOT NULL,
  title            VARCHAR(100) NOT NULL,
  description      TEXT         NOT NULL,
  category_id      INT          NOT NULL,
  location         VARCHAR(120) NOT NULL,
  building         VARCHAR(40)  NOT NULL DEFAULT '' COMMENT '楼栋/区域（宿管数据范围）',
  asset_id         BIGINT       NULL COMMENT '关联资产（可空；选设备报修时填）',
  reporter_id      BIGINT       NOT NULL,
  assignee_id      BIGINT       NULL,
  priority         ENUM('LOW','NORMAL','HIGH','URGENT') NOT NULL DEFAULT 'NORMAL',
  status           ENUM('PENDING','ASSIGNED','IN_PROGRESS','COMPLETED','CLOSED','CANCELLED') NOT NULL DEFAULT 'PENDING',
  version          INT          NOT NULL DEFAULT 0,
  due_at           DATETIME     NOT NULL,
  preferred_at     DATETIME     NULL COMMENT '期望上门时间（报修人预约）',
  accepted_at      DATETIME     NULL,
  completed_at     DATETIME     NULL,
  closed_at        DATETIME     NULL,
  completion_note  TEXT         NULL,
  rating           TINYINT      NULL,
  rating_comment   VARCHAR(500) NULL,
  created_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at       DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_ticket_no (ticket_no),
  KEY idx_ticket_status (status),
  KEY idx_ticket_reporter (reporter_id),
  KEY idx_ticket_assignee (assignee_id),
  KEY idx_ticket_created (created_at),
  KEY idx_ticket_due (due_at),
  KEY idx_ticket_reporter_created (reporter_id, created_at),
  KEY idx_ticket_assignee_created (assignee_id, created_at),
  KEY idx_ticket_status_created (status, created_at),
  KEY idx_ticket_building_created (building, created_at),
  KEY idx_ticket_asset (asset_id),
  CONSTRAINT fk_ticket_category FOREIGN KEY (category_id) REFERENCES category (id),
  CONSTRAINT fk_ticket_asset FOREIGN KEY (asset_id) REFERENCES asset (id) ON DELETE SET NULL,
  CONSTRAINT fk_ticket_reporter FOREIGN KEY (reporter_id) REFERENCES app_user (id),
  CONSTRAINT fk_ticket_assignee FOREIGN KEY (assignee_id) REFERENCES app_user (id),
  CONSTRAINT ck_ticket_rating CHECK (rating IS NULL OR rating BETWEEN 1 AND 5),
  CONSTRAINT ck_ticket_version CHECK (version >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='报修工单';

-- 工单操作时间线（谁，什么时候，做了什么，从什么状态到什么状态，备注）
CREATE TABLE ticket_event (
  id          BIGINT      NOT NULL AUTO_INCREMENT,
  ticket_id   BIGINT      NOT NULL,
  actor_id    BIGINT      NULL COMMENT '动作发起人（SUBMIT/CANCEL 为报修人，ASSIGN 为管理员等）',
  action      VARCHAR(20) NOT NULL COMMENT 'SUBMIT/ASSIGN/REASSIGN/ACCEPT/COMPLETE/CONFIRM/REJECT/CANCEL',
  from_status VARCHAR(20) NULL,
  to_status   VARCHAR(20) NOT NULL,
  note        VARCHAR(500) NULL,
  created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_event_ticket (ticket_id, created_at),
  CONSTRAINT fk_event_ticket FOREIGN KEY (ticket_id) REFERENCES ticket (id) ON DELETE CASCADE,
  CONSTRAINT fk_event_actor FOREIGN KEY (actor_id) REFERENCES app_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工单时间线/操作日志';

-- 站内通知
CREATE TABLE notification (
  id         BIGINT       NOT NULL AUTO_INCREMENT,
  user_id    BIGINT       NOT NULL,
  ticket_id  BIGINT       NULL,
  type       VARCHAR(30)  NOT NULL COMMENT 'ASSIGNED/ACCEPTED/COMPLETED/CLOSED/REJECTED 等',
  content    VARCHAR(500) NOT NULL,
  is_read    TINYINT(1)   NOT NULL DEFAULT 0,
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_notification_user (user_id, is_read),
  KEY idx_notification_ticket (ticket_id),
  CONSTRAINT fk_notification_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE,
  CONSTRAINT fk_notification_ticket FOREIGN KEY (ticket_id) REFERENCES ticket (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='站内通知';

-- 报修/完工照片（D6 启用）
CREATE TABLE attachment (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  ticket_id     BIGINT       NOT NULL,
  kind          ENUM('BEFORE','AFTER') NOT NULL DEFAULT 'BEFORE',
  original_name VARCHAR(255) NOT NULL,
  stored_name   VARCHAR(255) NOT NULL COMMENT '服务器上存的文件名（随机）',
  content_type  VARCHAR(100) NULL,
  note          VARCHAR(255) NULL COMMENT '图片说明（哪里坏 / 怎么看）',
  size_bytes    BIGINT       NOT NULL,
  uploader_id   BIGINT       NOT NULL,
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_attachment_ticket (ticket_id, kind),
  CONSTRAINT fk_attachment_ticket FOREIGN KEY (ticket_id) REFERENCES ticket (id) ON DELETE CASCADE,
  CONSTRAINT fk_attachment_uploader FOREIGN KEY (uploader_id) REFERENCES app_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工单照片';
