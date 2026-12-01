-- Mensajería directa entre docentes y estudiantes por sección.
CREATE TABLE tb_mensajes_directos (
    id BIGINT NOT NULL AUTO_INCREMENT,
    seccion_id BIGINT NOT NULL,
    docente_id BIGINT NOT NULL,
    estudiante_id BIGINT NOT NULL,
    emisor_usuario_id BIGINT NOT NULL,
    contenido VARCHAR(1000) NOT NULL,
    leido TINYINT(1) NOT NULL DEFAULT 0,
    leido_at DATETIME NULL DEFAULT NULL,
    is_active TINYINT(1) NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP,
    created_by VARCHAR(100) NOT NULL DEFAULT 'SISTEMA',
    updated_by VARCHAR(100) NULL,
    deleted_at TIMESTAMP NULL DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_mensajes_conversacion (seccion_id, docente_id, estudiante_id, created_at),
    KEY idx_mensajes_estudiante (estudiante_id, is_active),
    CONSTRAINT fk_mensajes_seccion FOREIGN KEY (seccion_id) REFERENCES tb_secciones (id) ON DELETE CASCADE,
    CONSTRAINT fk_mensajes_docente FOREIGN KEY (docente_id) REFERENCES tb_docentes (id) ON DELETE CASCADE,
    CONSTRAINT fk_mensajes_estudiante FOREIGN KEY (estudiante_id) REFERENCES tb_estudiantes (id) ON DELETE CASCADE,
    CONSTRAINT fk_mensajes_emisor FOREIGN KEY (emisor_usuario_id) REFERENCES tb_usuarios (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Mensajes directos entre docentes y estudiantes';
