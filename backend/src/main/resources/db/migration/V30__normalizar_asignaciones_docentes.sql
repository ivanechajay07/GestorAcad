-- ============================================================================
-- V30: normalización de la carga lectiva docente contra las secciones reales.
--
-- Regla de datos (solo normaliza tb_docente_asignaciones; NO toca notas, actas,
-- calificaciones, matrículas ni expedientes):
--   1) Se desactivan (is_active = 0, estado = 'RETIRADA', deleted_at = NOW())
--      las asignaciones activas que:
--        a) tienen seccion_id NULL (legado sin vínculo real),
--        b) están vinculadas a una sección cuyo docente_id difiere del docente
--           de la asignación, o
--        c) están vinculadas a una sección inactiva o sin docente.
--   2) Se inserta una asignación activa ('ASIGNADA') para cada sección activa
--      con docente_id no nulo que aún no tenga una asignación activa vinculada.
--      Los datos académicos (periodo, curso, código, sección, créditos y horas)
--      se toman de la sección y su curso.
--   No se eliminan filas. Las sentencias son idempotentes: una segunda
--   ejecución no desactiva ni inserta nada nuevo.
-- ============================================================================

-- 1) Desactivar asignaciones activas sin vínculo válido con una sección real.
UPDATE tb_docente_asignaciones a
LEFT JOIN tb_secciones s ON s.id = a.seccion_id
SET a.is_active = 0,
    a.estado = 'RETIRADA',
    a.deleted_at = NOW(),
    a.updated_by = 'MIGRACION'
WHERE a.is_active = 1
  AND (
      a.seccion_id IS NULL
      OR s.id IS NULL
      OR s.docente_id IS NULL
      OR s.docente_id <> a.docente_id
      OR s.is_active = 0
  );

-- 2) Crear la asignación activa de cada sección activa con docente que no la tenga.
INSERT INTO tb_docente_asignaciones
    (docente_id, seccion_id, periodo, curso, codigo_curso, seccion,
     creditos, horas_teoricas, horas_practicas, estado, created_by, is_active)
SELECT s.docente_id,
       s.id,
       p.codigo,
       c.nombre,
       c.codigo,
       s.codigo,
       c.creditos,
       c.horas_teoricas,
       c.horas_practicas,
       'ASIGNADA',
       'MIGRACION',
       1
  FROM tb_secciones s
  JOIN tb_periodos_academicos p ON p.id = s.periodo_id
  JOIN tb_cursos c ON c.id = s.curso_id
 WHERE s.is_active = 1
   AND s.docente_id IS NOT NULL
   AND NOT EXISTS (
       SELECT 1
         FROM tb_docente_asignaciones a
        WHERE a.seccion_id = s.id
          AND a.is_active = 1
   );
