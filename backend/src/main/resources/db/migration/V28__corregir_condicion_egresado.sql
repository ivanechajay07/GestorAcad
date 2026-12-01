-- Corrige la condición EGRESADO con una regla estricta de plan completado.
-- Un estudiante solo es EGRESADO cuando:
--   1. tiene al menos un detalle activo en un acta CERRADA,
--   2. su carrera tiene un plan activo con cursos,
--   3. todos los cursos activos de ese plan tienen al menos un detalle
--      aprobado en actas CERRADA del estudiante.
-- No se modifican créditos ni promedio. La sentencia es idempotente: recalcula
-- la condición desde los datos de origen en cada ejecución.
UPDATE tb_estudiantes e
LEFT JOIN (
    SELECT e2.id AS estudiante_id,
           COALESCE(plan_calc.total_cursos, 0) AS total_cursos,
           COALESCE(apr.cursos_aprobados, 0) AS cursos_aprobados,
           COALESCE(det.detalles_cerrados, 0) AS detalles_cerrados
      FROM tb_estudiantes e2
      LEFT JOIN (
          SELECT pl.carrera_id,
                 COUNT(DISTINCT pc.curso_id) AS total_cursos
            FROM tb_planes_estudio pl
            JOIN (
                SELECT carrera_id, MAX(id) AS plan_id
                  FROM tb_planes_estudio
                 WHERE is_active = 1
                 GROUP BY carrera_id
            ) latest ON latest.plan_id = pl.id
            JOIN tb_plan_cursos pc ON pc.plan_id = pl.id AND pc.is_active = 1
           WHERE pl.is_active = 1
           GROUP BY pl.carrera_id
      ) plan_calc ON plan_calc.carrera_id = e2.carrera_id
      LEFT JOIN (
          SELECT e3.id AS estudiante_id,
                 COUNT(DISTINCT pc.curso_id) AS cursos_aprobados
            FROM tb_estudiantes e3
            JOIN (
                SELECT carrera_id, MAX(id) AS plan_id
                  FROM tb_planes_estudio
                 WHERE is_active = 1
                 GROUP BY carrera_id
            ) latest ON latest.carrera_id = e3.carrera_id
            JOIN tb_plan_cursos pc ON pc.plan_id = latest.plan_id AND pc.is_active = 1
           WHERE EXISTS (
                SELECT 1
                  FROM tb_actas_detalle d
                  JOIN tb_actas a ON a.id = d.acta_id
                  JOIN tb_secciones s ON s.id = a.seccion_id
                 WHERE d.estudiante_id = e3.id
                   AND d.aprobado = 1
                   AND d.is_active = 1
                   AND a.estado = 'CERRADA'
                   AND s.curso_id = pc.curso_id
           )
           GROUP BY e3.id
      ) apr ON apr.estudiante_id = e2.id
      LEFT JOIN (
          SELECT d.estudiante_id,
                 COUNT(*) AS detalles_cerrados
            FROM tb_actas_detalle d
            JOIN tb_actas a ON a.id = d.acta_id
           WHERE a.estado = 'CERRADA'
             AND d.is_active = 1
           GROUP BY d.estudiante_id
      ) det ON det.estudiante_id = e2.id
) calc ON calc.estudiante_id = e.id
SET e.condicion = CASE
    WHEN calc.detalles_cerrados > 0
         AND calc.total_cursos > 0
         AND calc.cursos_aprobados >= calc.total_cursos THEN 'EGRESADO'
    WHEN e.condicion = 'EGRESADO' THEN 'REGULAR'
    ELSE e.condicion
END;
