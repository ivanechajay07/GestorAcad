-- Rúbricas por evaluación y evaluación por competencias.
CREATE TABLE `tb_rubrica_criterios` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `evaluacion_id` bigint NOT NULL,
  `nombre` varchar(150) COLLATE utf8mb4_unicode_ci NOT NULL,
  `descripcion` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `competencia` varchar(150) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `peso` decimal(5,2) NOT NULL DEFAULT '0.00',
  `orden` int NOT NULL DEFAULT '0',
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP,
  `created_by` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'SISTEMA',
  `updated_by` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `deleted_at` timestamp NULL DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_rubrica_criterios_evaluacion` (`evaluacion_id`,`is_active`,`orden`),
  CONSTRAINT `fk_rubrica_criterios_evaluacion` FOREIGN KEY (`evaluacion_id`) REFERENCES `tb_evaluaciones` (`id`) ON DELETE CASCADE,
  CONSTRAINT `chk_rubrica_criterio_peso` CHECK ((`peso` between 0 and 100))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Criterios de rúbrica por evaluación';

CREATE TABLE `tb_calificacion_criterios` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `calificacion_id` bigint NOT NULL,
  `criterio_id` bigint NOT NULL,
  `puntaje` decimal(5,2) NOT NULL DEFAULT '0.00',
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP,
  `created_by` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'SISTEMA',
  `updated_by` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `deleted_at` timestamp NULL DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_calificacion_criterio` (`calificacion_id`,`criterio_id`),
  KEY `idx_calificacion_criterios_criterio` (`criterio_id`),
  CONSTRAINT `fk_calificacion_criterios_calificacion` FOREIGN KEY (`calificacion_id`) REFERENCES `tb_calificaciones` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_calificacion_criterios_criterio` FOREIGN KEY (`criterio_id`) REFERENCES `tb_rubrica_criterios` (`id`) ON DELETE CASCADE,
  CONSTRAINT `chk_calificacion_criterio_puntaje` CHECK ((`puntaje` between 0 and 20))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Puntajes de rúbrica por calificación';
