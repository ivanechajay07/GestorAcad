-- Publicación controlada de notas por evaluación.
ALTER TABLE tb_evaluaciones
    ADD COLUMN publicado TINYINT(1) NOT NULL DEFAULT 1 AFTER nota_maxima;
