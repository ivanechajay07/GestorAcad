-- Vincula la carga académica del docente con la sección real que dicta.
-- La columna se mantiene nullable para no romper las asignaciones legadas.
ALTER TABLE tb_docente_asignaciones
    ADD COLUMN seccion_id BIGINT NULL AFTER docente_id,
    ADD KEY idx_asignaciones_seccion (seccion_id),
    ADD CONSTRAINT fk_asignaciones_seccion
        FOREIGN KEY (seccion_id) REFERENCES tb_secciones (id) ON DELETE SET NULL;

-- Backfill idempotente: solo completa asignaciones que aún no tienen sección.
-- Se exige coincidencia de periodo, curso, código de sección y docente para
-- evitar vincular una sección que pertenece a otro docente.
UPDATE tb_docente_asignaciones a
JOIN tb_periodos_academicos p ON p.codigo = a.periodo
JOIN tb_cursos c ON c.codigo = a.codigo_curso
JOIN tb_secciones s
  ON s.periodo_id = p.id
 AND s.curso_id = c.id
 AND s.codigo = a.seccion
 AND s.docente_id = a.docente_id
SET a.seccion_id = s.id
WHERE a.seccion_id IS NULL;
