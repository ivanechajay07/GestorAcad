-- Sección destino de las solicitudes de cambio de sección.
-- Permite registrar y ejecutar el traslado efectivo de la matrícula al aprobar.
ALTER TABLE tb_solicitudes_academicas
    ADD COLUMN seccion_destino_id BIGINT NULL AFTER seccion_id,
    ADD KEY idx_solicitudes_seccion_destino (seccion_destino_id),
    ADD CONSTRAINT fk_solicitudes_seccion_destino
        FOREIGN KEY (seccion_destino_id) REFERENCES tb_secciones (id) ON DELETE SET NULL;
