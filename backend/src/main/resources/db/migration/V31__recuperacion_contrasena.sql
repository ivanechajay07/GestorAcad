-- ============================================================================
-- V31: recuperación de contraseña con token de un solo uso.
--
-- Se almacena únicamente el hash SHA-256 del token (64 caracteres hex). El
-- token en claro viaja solo en el enlace enviado por correo y nunca se guarda
-- en la base de datos. Cada token expira a los 30 minutos y no puede reutilizarse.
-- ============================================================================

CREATE TABLE `tb_recuperacion_contrasena` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `usuario_id` bigint NOT NULL COMMENT 'Cuenta que solicita el restablecimiento',
  `token_hash` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'SHA-256 hex del token de un solo uso',
  `expira_at` datetime NOT NULL COMMENT 'Fecha/hora de expiración del token',
  `usado_at` datetime DEFAULT NULL COMMENT 'Fecha/hora en que el token fue consumido',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `created_by` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_recuperacion_token_hash` (`token_hash`),
  KEY `idx_recuperacion_usuario` (`usuario_id`),
  CONSTRAINT `fk_recuperacion_usuario` FOREIGN KEY (`usuario_id`) REFERENCES `tb_usuarios` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Tokens de recuperación de contraseña de un solo uso';
