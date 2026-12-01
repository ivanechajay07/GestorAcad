-- Recalcula el expediente académico de los estudiantes que tienen actas
-- cerradas. Es idempotente: cada ejecución reconstruye los valores desde cero.
-- Los estudiantes sin actas cerradas conservan sus valores manuales: no hay
-- base académica para recalcularlos y no deben quedar en cero.
--
-- Créditos aprobados: suma de los créditos de los detalles aprobados.
-- Promedio ponderado: promedio de los detalles activos ponderado por los
-- créditos del curso (se usa el crédito almacenado en el detalle y, si viene
-- vacío, el crédito actual del curso).
UPDATE tb_estudiantes e
JOIN (
    SELECT d.estudiante_id,
           COALESCE(SUM(CASE WHEN d.aprobado = 1 THEN d.creditos ELSE 0 END), 0) AS creditos_aprobados,
           COALESCE(
               ROUND(
                   SUM(d.promedio * COALESCE(NULLIF(d.creditos, 0), c.creditos))
                   / NULLIF(SUM(COALESCE(NULLIF(d.creditos, 0), c.creditos)), 0),
                   2
               ),
               0.00
           ) AS promedio_ponderado
      FROM tb_actas_detalle d
      JOIN tb_actas a ON a.id = d.acta_id
      JOIN tb_secciones s ON s.id = a.seccion_id
      JOIN tb_cursos c ON c.id = s.curso_id
     WHERE a.estado = 'CERRADA'
       AND d.is_active = 1
     GROUP BY d.estudiante_id
) calc ON calc.estudiante_id = e.id
SET e.creditos_aprobados = COALESCE(calc.creditos_aprobados, 0),
    e.promedio_ponderado = COALESCE(calc.promedio_ponderado, 0.00);

-- Ajusta la condición a EGRESADO solo cuando los créditos aprobados cubren el
-- total del plan de estudios vigente de la carrera. Si deja de cumplirse y la
-- condición era EGRESADO, vuelve a REGULAR. Cualquier otra condición manual
-- (OBSERVADO, TERCIO_SUPERIOR, DECIMO_SUPERIOR, etc.) se preserva.
UPDATE tb_estudiantes e
LEFT JOIN (
    SELECT pl.carrera_id,
           SUM(c.creditos) AS total_creditos
      FROM tb_planes_estudio pl
      JOIN (
          SELECT carrera_id, MAX(id) AS plan_id
            FROM tb_planes_estudio
           WHERE is_active = 1
           GROUP BY carrera_id
      ) latest ON latest.plan_id = pl.id
      JOIN tb_plan_cursos pc ON pc.plan_id = pl.id AND pc.is_active = 1
      JOIN tb_cursos c ON c.id = pc.curso_id
     WHERE pl.is_active = 1
     GROUP BY pl.carrera_id
) plan_calc ON plan_calc.carrera_id = e.carrera_id
SET e.condicion = CASE
    WHEN plan_calc.total_creditos > 0 AND e.creditos_aprobados >= plan_calc.total_creditos THEN 'EGRESADO'
    WHEN e.condicion = 'EGRESADO' THEN 'REGULAR'
    ELSE e.condicion
END;
