-- ============================================================================
-- V31.1: garantiza la columna de presencia `ultima_conexion`.
--
-- Las instalaciones inicializadas con `database/*.sql` eliminan
-- `tb_usuarios.ultimo_login` en la normalización (H-04), pero no crean
-- `ultima_conexion`. La migración V32 la usa como referencia (`AFTER`) para
-- añadir `token_version`, por lo que una base creada desde esos scripts
-- fallaba en CI.
--
-- En bases creadas desde V1 la columna ya existe: la migración no hace nada.
-- ============================================================================

SET @existe_ultima_conexion := (
    SELECT COUNT(*)
      FROM information_schema.COLUMNS
     WHERE TABLE_SCHEMA = DATABASE()
       AND TABLE_NAME = 'tb_usuarios'
       AND COLUMN_NAME = 'ultima_conexion'
);

SET @sql_ultima_conexion := IF(
    @existe_ultima_conexion = 0,
    'ALTER TABLE `tb_usuarios` ADD COLUMN `ultima_conexion` DATETIME(6) NULL COMMENT ''Fecha y hora de la última actividad''',
    'SELECT 1'
);

PREPARE stmt_ultima_conexion FROM @sql_ultima_conexion;
EXECUTE stmt_ultima_conexion;
DEALLOCATE PREPARE stmt_ultima_conexion;

-- Las instalaciones con `database/*.sql` tampoco crean `avatar`, que la
-- entidad `Usuario` y Hibernate esperan. En bases creadas desde V1 ya existe.
SET @existe_avatar := (
    SELECT COUNT(*)
      FROM information_schema.COLUMNS
     WHERE TABLE_SCHEMA = DATABASE()
       AND TABLE_NAME = 'tb_usuarios'
       AND COLUMN_NAME = 'avatar'
);

SET @sql_avatar := IF(
    @existe_avatar = 0,
    'ALTER TABLE `tb_usuarios` ADD COLUMN `avatar` TEXT NULL COMMENT ''Avatar del usuario''',
    'SELECT 1'
);

PREPARE stmt_avatar FROM @sql_avatar;
EXECUTE stmt_avatar;
DEALLOCATE PREPARE stmt_avatar;
