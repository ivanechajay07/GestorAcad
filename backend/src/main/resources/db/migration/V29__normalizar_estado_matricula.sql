-- ============================================================================
-- V29: normalización del estado de matrícula del estudiante.
--
-- Regla de datos (solo normaliza el padrón estudiantil; NO toca notas, actas,
-- calificaciones ni expedientes):
--   1) Un estudiante con estado_matricula = 'MATRICULADO' que no tiene
--      ninguna matrícula activa (is_active = 1, estado = 'MATRICULADO') en una
--      sección del periodo académico actual (es_actual = 1, is_active = 1)
--      pasa a 'PENDIENTE'.
--   2) Un estudiante con estado_matricula = 'PENDIENTE' que sí tiene al menos
--      una matrícula activa en el periodo actual pasa a 'MATRICULADO'.
--   No se modifican RESERVA, SUSPENDIDO ni ningún otro estado. No se eliminan
--   matrículas. Ambas sentencias recalculan el estado desde los datos de origen,
--   por lo que son idempotentes.
-- ============================================================================

-- 1) MATRICULADO sin matrícula activa en el periodo vigente -> PENDIENTE.
UPDATE tb_estudiantes e
SET e.estado_matricula = 'PENDIENTE'
WHERE e.estado_matricula = 'MATRICULADO'
  AND e.is_active = 1
  AND NOT EXISTS (
      SELECT 1
        FROM tb_matriculas m
        JOIN tb_secciones s ON s.id = m.seccion_id
        JOIN tb_periodos_academicos p ON p.id = s.periodo_id
       WHERE m.estudiante_id = e.id
         AND m.is_active = 1
         AND m.estado = 'MATRICULADO'
         AND p.es_actual = 1
         AND p.is_active = 1
  );

-- 2) PENDIENTE con matrícula activa en el periodo vigente -> MATRICULADO.
UPDATE tb_estudiantes e
SET e.estado_matricula = 'MATRICULADO'
WHERE e.estado_matricula = 'PENDIENTE'
  AND e.is_active = 1
  AND EXISTS (
      SELECT 1
        FROM tb_matriculas m
        JOIN tb_secciones s ON s.id = m.seccion_id
        JOIN tb_periodos_academicos p ON p.id = s.periodo_id
       WHERE m.estudiante_id = e.id
         AND m.is_active = 1
         AND m.estado = 'MATRICULADO'
         AND p.es_actual = 1
         AND p.is_active = 1
  );
