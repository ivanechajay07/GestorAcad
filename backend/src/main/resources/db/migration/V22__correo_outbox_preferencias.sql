-- Bandeja de salida de correo con reintentos y preferencias de notificación por usuario.

CREATE TABLE `tb_correo_outbox` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `destinatario` VARCHAR(150) NOT NULL,
    `asunto` VARCHAR(200) NOT NULL,
    `cuerpo` VARCHAR(2000) NOT NULL,
    `enlace` VARCHAR(255) NULL,
    `estado` VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE',
    `intentos` INT NOT NULL DEFAULT 0,
    `ultimo_error` VARCHAR(500) NULL,
    `programado_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `enviado_at` TIMESTAMP NULL DEFAULT NULL,
    `is_active` TINYINT(1) NOT NULL DEFAULT 1,
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` TIMESTAMP NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP,
    `created_by` VARCHAR(100) NOT NULL DEFAULT 'SISTEMA',
    `updated_by` VARCHAR(100) NULL,
    `deleted_at` TIMESTAMP NULL DEFAULT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_correo_outbox_pendientes` (`estado`, `programado_at`, `intentos`),
    KEY `idx_correo_outbox_destinatario` (`destinatario`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Cola de correos pendientes con reintentos';

CREATE TABLE `tb_preferencias_notificacion` (
    `id` BIGINT NOT NULL AUTO_INCREMENT,
    `usuario_id` BIGINT NOT NULL,
    `email_enabled` TINYINT(1) NOT NULL DEFAULT 1,
    `push_enabled` TINYINT(1) NOT NULL DEFAULT 1,
    `is_active` TINYINT(1) NOT NULL DEFAULT 1,
    `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at` TIMESTAMP NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP,
    `created_by` VARCHAR(100) NOT NULL DEFAULT 'SISTEMA',
    `updated_by` VARCHAR(100) NULL,
    `deleted_at` TIMESTAMP NULL DEFAULT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_preferencias_notificacion_usuario` (`usuario_id`),
    CONSTRAINT `fk_preferencias_notificacion_usuario`
        FOREIGN KEY (`usuario_id`) REFERENCES `tb_usuarios` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Preferencias de notificación por usuario';
