-- Lab1 数据库初始化脚本
-- 对应 docs/database.md 第 9 节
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
