-- Archivos adjuntos para materiales, entregas y justificaciones.
ALTER TABLE tb_materiales
    ADD COLUMN archivo_nombre VARCHAR(255) NULL,
    ADD COLUMN archivo_ruta VARCHAR(500) NULL,
    ADD COLUMN archivo_tipo VARCHAR(100) NULL,
    ADD COLUMN archivo_tamanio BIGINT NULL;

ALTER TABLE tb_entregas_tarea
    ADD COLUMN archivo_nombre VARCHAR(255) NULL,
    ADD COLUMN archivo_ruta VARCHAR(500) NULL,
    ADD COLUMN archivo_tipo VARCHAR(100) NULL,
    ADD COLUMN archivo_tamanio BIGINT NULL;

ALTER TABLE tb_justificaciones_asistencia
    ADD COLUMN archivo_nombre VARCHAR(255) NULL,
    ADD COLUMN archivo_ruta VARCHAR(500) NULL,
    ADD COLUMN archivo_tipo VARCHAR(100) NULL,
    ADD COLUMN archivo_tamanio BIGINT NULL;
