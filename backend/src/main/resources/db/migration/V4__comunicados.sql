-- Comunicados por sección y registro de lectura por estudiante.
CREATE TABLE tb_comunicados (
    id BIGINT NOT NULL AUTO_INCREMENT,
    seccion_id BIGINT NOT NULL,
    titulo VARCHAR(150) NOT NULL,
    mensaje VARCHAR(1000) NOT NULL,
    tipo VARCHAR(20) NOT NULL DEFAULT 'INFO',
    publicado_por VARCHAR(100) NOT NULL,
    fecha_publicacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_active TINYINT(1) NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP,
    created_by VARCHAR(100) NOT NULL DEFAULT 'SISTEMA',
    updated_by VARCHAR(100) NULL,
    deleted_at TIMESTAMP NULL DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_comunicados_seccion (seccion_id, is_active, fecha_publicacion),
    CONSTRAINT fk_comunicados_seccion FOREIGN KEY (seccion_id) REFERENCES tb_secciones (id) ON DELETE CASCADE,
    CONSTRAINT chk_comunicado_tipo CHECK (tipo IN ('INFO', 'AVISO', 'URGENTE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Comunicados publicados por sección';

CREATE TABLE tb_comunicado_lecturas (
    id BIGINT NOT NULL AUTO_INCREMENT,
    comunicado_id BIGINT NOT NULL,
    estudiante_id BIGINT NOT NULL,
    leido_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_active TINYINT(1) NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP,
    created_by VARCHAR(100) NOT NULL DEFAULT 'SISTEMA',
    updated_by VARCHAR(100) NULL,
    deleted_at TIMESTAMP NULL DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_comunicado_lectura (comunicado_id, estudiante_id),
    KEY idx_comunicado_lecturas_estudiante (estudiante_id, is_active),
    CONSTRAINT fk_comunicado_lecturas_comunicado FOREIGN KEY (comunicado_id) REFERENCES tb_comunicados (id) ON DELETE CASCADE,
    CONSTRAINT fk_comunicado_lecturas_estudiante FOREIGN KEY (estudiante_id) REFERENCES tb_estudiantes (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Estado de lectura de comunicados por estudiante';
