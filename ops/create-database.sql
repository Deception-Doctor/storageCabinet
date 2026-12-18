-- 仓库管理系统独立库：与 helix 共用 192.168.10.208 这一 MySQL 实例，库名与账号完全隔离。
--
-- 本环境（Base 192.168.10.208）已于 2026-12-11 执行完毕，无需重复执行：
--   库      db_warehouse，utf8mb4 / utf8mb4_0900_ai_ci（与 db_helix 一致）
--   账号    warehouse@'%'，仅授予 db_warehouse.* ，访问不到 db_helix / db_helix_dev
--   口令    随机生成，只写在 backend/.env.dev.local（已进 .gitignore，勿提交）
--
-- 换环境重建时把 CHANGE_ME_STRONG_PASSWORD 换成实际强口令，并同步应用侧配置。
-- 首次启动前必须提供 BCrypt 口令摘要，否则 Liquibase 的 preConditions 会直接 HALT：
--   WAREHOUSE_ADMIN_USERNAME       默认 admin
--   WAREHOUSE_ADMIN_PASSWORD_HASH  60 位，以 $2a$/$2b$/$2y$ 开头
-- 生成方式：python3 -c "import bcrypt;print(bcrypt.hashpw(b'YourPassword', bcrypt.gensalt(10)).decode())"
--
-- 用法：mysql -h 192.168.10.208 -u root -p < ops/create-database.sql

CREATE DATABASE IF NOT EXISTS db_warehouse
    DEFAULT CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'warehouse'@'%' IDENTIFIED BY 'CHANGE_ME_STRONG_PASSWORD';
ALTER USER 'warehouse'@'%' IDENTIFIED BY 'CHANGE_ME_STRONG_PASSWORD';

-- Liquibase 需要 CREATE/ALTER/INDEX/DROP 才能建表和登记 DATABASECHANGELOG。
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, DROP, REFERENCES
    ON db_warehouse.* TO 'warehouse'@'%';
FLUSH PRIVILEGES;

-- 表结构、权限目录和首个管理员由应用启动时的 Liquibase 自动创建，不手工建表。
-- 会话存在 Redis：与 helix 共用实例但使用独立库号 WAREHOUSE_REDIS_DATABASE=2。
