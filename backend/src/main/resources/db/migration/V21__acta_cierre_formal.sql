-- Cierre formal de acta: firma digital (hash SHA-256), revisor y fecha de firma.
ALTER TABLE tb_actas
    ADD COLUMN hash_firma VARCHAR(64) NULL AFTER cerrada_por,
    ADD COLUMN firmada_por VARCHAR(100) NULL AFTER hash_firma,
    ADD COLUMN firmada_at DATETIME NULL AFTER firmada_por;
