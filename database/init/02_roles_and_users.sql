-- Database accounts. The API never connects as root.
-- Passwords are development-only test values; they must match docker-compose.yml.

-- Account used by the API. Grants are added per table/view/procedure once 01_schema.sql has tables,
-- following the least-privilege principle (no DDL, no GRANT OPTION). Justification: docs/permissions.md.
CREATE USER IF NOT EXISTS 'api_user_account'@'%' IDENTIFIED BY 'api_dev_password';

-- Account used ONLY by Flyway at API startup to build and change the database structure.
-- ALL on fleetmaster.* = may create tables, views, procedures and triggers in THIS database only.
-- WITH GRANT OPTION = later migrations can give api_user_account its rights on views and procedures.
-- It has no global rights, so it cannot create users or touch other databases.
CREATE USER IF NOT EXISTS 'flyway_migrator'@'%' IDENTIFIED BY 'flyway_dev_password';
GRANT ALL PRIVILEGES ON fleetmaster.* TO 'flyway_migrator'@'%' WITH GRANT OPTION;


-- ---------- Internal FleetMaster employees ----------
-- Use case: they work only through the DBMS (DataGrip/DBeaver), never through the API.
-- Rights go to roles; users get a role. The rights on views are granted by Flyway (V403),
-- because the views do not exist yet when this script runs.
CREATE ROLE IF NOT EXISTS 'role_junior', 'role_mid_level', 'role_senior';

-- Role hierarchy: a mid-level employee can do everything a junior can, plus more.
GRANT 'role_junior' TO 'role_mid_level';

CREATE USER IF NOT EXISTS 'junior_user'@'%' IDENTIFIED BY 'junior_dev_password';
CREATE USER IF NOT EXISTS 'mid_user'@'%'    IDENTIFIED BY 'mid_dev_password';
CREATE USER IF NOT EXISTS 'senior_user'@'%' IDENTIFIED BY 'senior_dev_password';

GRANT 'role_junior'    TO 'junior_user'@'%';
GRANT 'role_mid_level' TO 'mid_user'@'%';
GRANT 'role_senior'    TO 'senior_user'@'%';

-- MySQL roles are inactive until activated: activate them automatically at login.
SET DEFAULT ROLE ALL TO 'junior_user'@'%', 'mid_user'@'%', 'senior_user'@'%';



-- ---------- Backups (database/backup/backup.sh) ----------
-- Can read everything but change nothing.
CREATE USER IF NOT EXISTS 'backup_user'@'%' IDENTIFIED BY 'backup_dev_password';
GRANT SELECT, SHOW VIEW, TRIGGER ON fleetmaster.* TO 'backup_user'@'%';
-- SHOW GRANTS of the other accounts, so a backup also contains their rights
GRANT SELECT ON mysql.* TO 'backup_user'@'%';
-- RELOAD: FLUSH; REPLICATION CLIENT: binary log position; SHOW_ROUTINE: code of the procedures
GRANT RELOAD, REPLICATION CLIENT, SHOW_ROUTINE ON *.* TO 'backup_user'@'%';