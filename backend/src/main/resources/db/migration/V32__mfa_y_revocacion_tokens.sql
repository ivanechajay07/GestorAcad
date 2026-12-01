-- ============================================================================
-- V32: MFA/TOTP por cuenta y revocación global de tokens.
--
-- * token_version se incluye como claim "ver" en los JWT. Al cambiar o
--   restablecer la contraseña se incrementa y todos los access/refresh tokens
--   emitidos antes dejan de ser válidos. Activar/desactivar MFA no lo modifica
--   para no invalidar la sesión que realiza el cambio.
-- * tb_usuario_mfa guarda el secreto TOTP (Base32) y el estado de bloqueo de
--   los desafíos MFA. El secreto solo queda activo tras confirmar un código.
-- * tb_usuario_mfa_recovery guarda únicamente hashes SHA-256 de los códigos de
--   recuperación de un solo uso; el valor en claro se entrega una única vez.
-- ============================================================================

ALTER TABLE `tb_usuarios`
  ADD COLUMN `token_version` int NOT NULL DEFAULT 0
    COMMENT 'Versión de tokens: se incrementa para revocar access/refresh previos'
    AFTER `ultima_conexion`;

CREATE TABLE `tb_usuario_mfa` (
  `usuario_id` bigint NOT NULL,
  `secret_base32` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'Secreto TOTP codificado en Base32 (RFC 4648)',
  `enabled` tinyint(1) NOT NULL DEFAULT 0 COMMENT '1 cuando el usuario confirmó un código TOTP válido',
  `failed_attempts` int NOT NULL DEFAULT 0 COMMENT 'Intentos fallidos consecutivos de verificación MFA',
  `locked_until` datetime DEFAULT NULL COMMENT 'Bloqueo temporal de verificación MFA',
  `confirmed_at` datetime DEFAULT NULL COMMENT 'Fecha/hora de activación confirmada del MFA',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`usuario_id`),
  CONSTRAINT `fk_usuario_mfa_usuario` FOREIGN KEY (`usuario_id`)
    REFERENCES `tb_usuarios` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Configuración de autenticación multifactor (TOTP) por usuario';

CREATE TABLE `tb_usuario_mfa_recovery` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `usuario_id` bigint NOT NULL,
  `code_hash` char(64) COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'SHA-256 hex del código de recuperación',
  `used_at` datetime DEFAULT NULL COMMENT 'Fecha/hora en que el código fue consumido',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_mfa_recovery_usuario` (`usuario_id`),
  KEY `idx_mfa_recovery_hash` (`usuario_id`, `code_hash`),
  CONSTRAINT `fk_mfa_recovery_usuario` FOREIGN KEY (`usuario_id`)
    REFERENCES `tb_usuarios` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='Códigos de recuperación MFA de un solo uso (solo hashes)';
