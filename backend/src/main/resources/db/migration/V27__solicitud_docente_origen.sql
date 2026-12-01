-- Origen de una solicitud derivada: permite enlazar el cambio de nota con la
-- revisión de nota que lo originó y devolver al estudiante el resultado final.
ALTER TABLE tb_solicitudes_docente
    ADD COLUMN origen_id BIGINT NULL AFTER estudiante_id,
    ADD KEY idx_solicitud_docente_origen (origen_id),
    ADD CONSTRAINT fk_solicitud_docente_origen FOREIGN KEY (origen_id)
        REFERENCES tb_solicitudes_docente (id) ON DELETE SET NULL;
