-- Lab1 + Lab2 数据库初始化脚本（表结构见 docs/database.md：users/tasks 及 Lab2 各表）
-- 注意：此文件仅供手动执行参考，不会被 Spring Boot 自动运行
--       开发阶段建表由 spring.jpa.hibernate.ddl-auto=update 自动完成

CREATE DATABASE IF NOT EXISTS lab1
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE lab1;

-- -------------------------------------------------------
-- users 表
-- -------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    username      VARCHAR(20)  NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username)
);

-- -------------------------------------------------------
-- tasks 表
-- -------------------------------------------------------
CREATE TABLE IF NOT EXISTS tasks (
    id          BIGINT                              NOT NULL AUTO_INCREMENT,
    user_id     BIGINT                              NOT NULL,
    title       VARCHAR(100)                        NOT NULL,
    description TEXT,
    status      ENUM('TODO', 'IN_PROGRESS', 'DONE') NOT NULL DEFAULT 'TODO',
    priority    ENUM('LOW', 'MEDIUM', 'HIGH')        NOT NULL DEFAULT 'MEDIUM',
    due_at      DATETIME                            NOT NULL,
    created_at  DATETIME                            NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME                            NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_tasks_user
        FOREIGN KEY (user_id) REFERENCES users (id)
        ON DELETE CASCADE,
    INDEX idx_tasks_user_id (user_id),
    INDEX idx_tasks_user_status_priority (user_id, status, priority)
);

-- -------------------------------------------------------
-- teams 表（Lab2 新增）
-- -------------------------------------------------------
CREATE TABLE IF NOT EXISTS teams (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    name       VARCHAR(100) NOT NULL,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

-- -------------------------------------------------------
-- team_members 表（Lab2 新增）
-- uk_team_user 唯一约束防止重复加人
-- -------------------------------------------------------
CREATE TABLE IF NOT EXISTS team_members (
    id        BIGINT      NOT NULL AUTO_INCREMENT,
    team_id   BIGINT      NOT NULL,
    user_id   BIGINT      NOT NULL,
    role      VARCHAR(20) NOT NULL,
    joined_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_team_user       UNIQUE (team_id, user_id),
    CONSTRAINT fk_team_members_team
        FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE,
    CONSTRAINT fk_team_members_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

-- -------------------------------------------------------
-- team_tasks 表（Lab2 新增）
-- -------------------------------------------------------
CREATE TABLE IF NOT EXISTS team_tasks (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    team_id     BIGINT       NOT NULL,
    creator_id  BIGINT       NOT NULL,
    assignee_id BIGINT,
    title       VARCHAR(100) NOT NULL,
    description TEXT,
    status      VARCHAR(20)  NOT NULL,
    priority    VARCHAR(20)  NOT NULL,
    due_at      DATETIME     NOT NULL,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_team_tasks_team
        FOREIGN KEY (team_id)    REFERENCES teams(id) ON DELETE CASCADE,
    CONSTRAINT fk_team_tasks_creator
        FOREIGN KEY (creator_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_team_tasks_assignee
        FOREIGN KEY (assignee_id) REFERENCES users(id) ON DELETE SET NULL,
    INDEX idx_team_tasks_team_id    (team_id),
    INDEX idx_team_tasks_assignee_id (assignee_id)
);

-- =======================================================
-- 以下为 Lab3 增量段（任务依赖 + 团队活动日志）
-- 设计依据：docs/lab3_dev_plan.md §3 / §4.1
-- =======================================================

-- -------------------------------------------------------
-- personal_task_dependencies 表（Lab3 新增）
-- 个人任务之间的有向依赖：task_id 依赖 depends_on_task_id
-- 与 tasks 表 ON DELETE CASCADE，删任务时自动清理依赖
-- -------------------------------------------------------
CREATE TABLE IF NOT EXISTS personal_task_dependencies (
    id                  BIGINT   NOT NULL AUTO_INCREMENT,
    task_id             BIGINT   NOT NULL,
    depends_on_task_id  BIGINT   NOT NULL,
    created_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_ptd_pair       UNIQUE (task_id, depends_on_task_id),
    CONSTRAINT ck_ptd_no_self    CHECK (task_id <> depends_on_task_id),
    CONSTRAINT fk_ptd_task       FOREIGN KEY (task_id)
        REFERENCES tasks(id) ON DELETE CASCADE,
    CONSTRAINT fk_ptd_depends_on FOREIGN KEY (depends_on_task_id)
        REFERENCES tasks(id) ON DELETE CASCADE,
    INDEX idx_ptd_task    (task_id),
    INDEX idx_ptd_depends (depends_on_task_id)
);

-- -------------------------------------------------------
-- team_task_dependencies 表（Lab3 新增）
-- 团队任务依赖：在同一 team_id 下，task_id 依赖 depends_on_task_id
-- 跨团队依赖在 Service 层用 team_id 校验拒绝
-- -------------------------------------------------------
CREATE TABLE IF NOT EXISTS team_task_dependencies (
    id                  BIGINT   NOT NULL AUTO_INCREMENT,
    team_id             BIGINT   NOT NULL,
    task_id             BIGINT   NOT NULL,
    depends_on_task_id  BIGINT   NOT NULL,
    created_at          DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_ttd_triplet    UNIQUE (team_id, task_id, depends_on_task_id),
    CONSTRAINT ck_ttd_no_self    CHECK (task_id <> depends_on_task_id),
    CONSTRAINT fk_ttd_team       FOREIGN KEY (team_id)
        REFERENCES teams(id) ON DELETE CASCADE,
    CONSTRAINT fk_ttd_task       FOREIGN KEY (task_id)
        REFERENCES team_tasks(id) ON DELETE CASCADE,
    CONSTRAINT fk_ttd_depends_on FOREIGN KEY (depends_on_task_id)
        REFERENCES team_tasks(id) ON DELETE CASCADE,
    INDEX idx_ttd_team_task (team_id, task_id)
);

-- -------------------------------------------------------
-- team_activities 表（Lab3 新增）
-- 团队级写操作审计日志，按 team_id + created_at DESC 索引
-- 解散团队时随团队一并 ON DELETE CASCADE
-- -------------------------------------------------------
CREATE TABLE IF NOT EXISTS team_activities (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    team_id      BIGINT      NOT NULL,
    actor_id     BIGINT      NOT NULL,
    action       VARCHAR(64) NOT NULL,
    target_type  VARCHAR(32) NOT NULL,
    target_id    BIGINT,
    payload_json TEXT,
    created_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_ta_team FOREIGN KEY (team_id)
        REFERENCES teams(id) ON DELETE CASCADE,
    INDEX idx_ta_team_created (team_id, created_at)
);

-- =======================================================
-- 以下为 Lab4 增量段（任务操作日志）
-- 设计依据：docs/lab4_dev_plan.md §5 / §6
-- 注意：为保留删除后的历史记录，日志表不对 tasks / team_tasks 建级联外键
-- =======================================================

-- -------------------------------------------------------
-- personal_task_logs 表（Lab4 新增）
-- 个人任务关键操作日志；owner_user_id 用于权限过滤
-- -------------------------------------------------------
CREATE TABLE IF NOT EXISTS personal_task_logs (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    task_id             BIGINT       NOT NULL,
    owner_user_id       BIGINT       NOT NULL,
    actor_id            BIGINT       NOT NULL,
    actor_name_snapshot VARCHAR(100) NOT NULL,
    action              VARCHAR(64)  NOT NULL,
    target_type         VARCHAR(32)  NOT NULL,
    summary             VARCHAR(255) NOT NULL,
    detail_json         TEXT,
    task_title_snapshot VARCHAR(100),
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_ptl_task_created  (task_id, created_at),
    INDEX idx_ptl_owner_created (owner_user_id, created_at)
);

-- -------------------------------------------------------
-- team_task_logs 表（Lab4 新增）
-- 团队任务关键操作日志；team_id + task_id 用于权限过滤与日志查询
-- -------------------------------------------------------
CREATE TABLE IF NOT EXISTS team_task_logs (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    team_id             BIGINT       NOT NULL,
    task_id             BIGINT       NOT NULL,
    actor_id            BIGINT       NOT NULL,
    actor_name_snapshot VARCHAR(100) NOT NULL,
    action              VARCHAR(64)  NOT NULL,
    target_type         VARCHAR(32)  NOT NULL,
    summary             VARCHAR(255) NOT NULL,
    detail_json         TEXT,
    task_title_snapshot VARCHAR(100),
    created_at          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_ttl_team_task_created (team_id, task_id, created_at),
    INDEX idx_ttl_team_created      (team_id, created_at)
);

-- -------------------------------------------------------
-- notifications 表（Lab4 新增）
-- 面向单个收件人的站内通知，带未读状态；当前用于成员离队后提醒 Owner/Admin 重新分配任务。
-- 不对团队/任务做级联外键：通知是独立提醒，团队或任务变动不应连带删除历史提醒。
-- -------------------------------------------------------
CREATE TABLE IF NOT EXISTS notifications (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    recipient_user_id BIGINT       NOT NULL,
    team_id           BIGINT,
    type              VARCHAR(64)  NOT NULL,
    message           VARCHAR(500) NOT NULL,
    payload_json      TEXT,
    is_read           BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_notif_recipient_read_created (recipient_user_id, is_read, created_at)
);
