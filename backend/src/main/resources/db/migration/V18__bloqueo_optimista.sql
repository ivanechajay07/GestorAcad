-- Bloqueo optimista para calificaciones y actas: evita que dos guardados
-- concurrentes sobrescriban silenciosamente el trabajo del otro.
ALTER TABLE tb_calificaciones
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE tb_actas
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
