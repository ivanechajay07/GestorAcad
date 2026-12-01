-- Adjuntos en la mensajería directa docente-estudiante.
ALTER TABLE tb_mensajes_directos
    ADD COLUMN adjunto_nombre VARCHAR(255) NULL,
    ADD COLUMN adjunto_ruta VARCHAR(500) NULL,
    ADD COLUMN adjunto_tipo VARCHAR(150) NULL,
    ADD COLUMN adjunto_tamano BIGINT NULL;
