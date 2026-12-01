-- Historial académico de demostración para Lucía Vega (2023-010482).
-- Permite que la malla curricular y el encabezado del portal muestren
-- el mismo avance, calculado a partir de actas cerradas reales.

-- Periodos históricos previos al periodo vigente 2026-II.
INSERT INTO tb_periodos_academicos
    (codigo, nombre, fecha_inicio, fecha_fin, matricula_inicio, matricula_fin, es_actual, is_active, created_by)
SELECT '2024-I', 'Periodo Académico 2024-I', '2024-03-25', '2024-07-12', '2024-03-04', '2024-03-22', 0, 1, 'SISTEMA'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM tb_periodos_academicos WHERE codigo = '2024-I');

INSERT INTO tb_periodos_academicos
    (codigo, nombre, fecha_inicio, fecha_fin, matricula_inicio, matricula_fin, es_actual, is_active, created_by)
SELECT '2024-II', 'Periodo Académico 2024-II', '2024-08-12', '2024-12-13', '2024-07-29', '2024-08-09', 0, 1, 'SISTEMA'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM tb_periodos_academicos WHERE codigo = '2024-II');

INSERT INTO tb_periodos_academicos
    (codigo, nombre, fecha_inicio, fecha_fin, matricula_inicio, matricula_fin, es_actual, is_active, created_by)
SELECT '2025-I', 'Periodo Académico 2025-I', '2025-03-24', '2025-07-11', '2025-03-03', '2025-03-21', 0, 1, 'SISTEMA'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM tb_periodos_academicos WHERE codigo = '2025-I');

INSERT INTO tb_periodos_academicos
    (codigo, nombre, fecha_inicio, fecha_fin, matricula_inicio, matricula_fin, es_actual, is_active, created_by)
SELECT '2025-II', 'Periodo Académico 2025-II', '2025-08-11', '2025-12-12', '2025-07-28', '2025-08-08', 0, 1, 'SISTEMA'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM tb_periodos_academicos WHERE codigo = '2025-II');

-- Secciones históricas de los ciclos 1 a 5 del plan de Ingeniería de Sistemas.
-- Se omite el curso que la estudiante tiene matriculado en el periodo vigente.
INSERT INTO tb_secciones
    (periodo_id, curso_id, docente_id, codigo, capacidad, turno, aula, is_active, created_by)
SELECT p.id, pc.curso_id, NULL, 'A', 30, 'MAÑANA', CONCAT('A-', 100 + pc.ciclo), 1, 'SISTEMA'
FROM tb_plan_cursos pc
JOIN tb_planes_estudio pl ON pl.id = pc.plan_id AND pl.codigo = 'PLAN-IS-2026'
JOIN tb_estudiantes e ON e.codigo = '2023-010482'
JOIN tb_periodos_academicos p ON p.codigo = CASE pc.ciclo
        WHEN 1 THEN '2024-I'
        WHEN 2 THEN '2024-II'
        WHEN 3 THEN '2025-I'
        WHEN 4 THEN '2025-II'
        WHEN 5 THEN '2026-I'
    END
WHERE pc.is_active = 1
  AND pc.ciclo BETWEEN 1 AND 5
  AND NOT EXISTS (
      SELECT 1
      FROM tb_matriculas m
      JOIN tb_secciones sc ON sc.id = m.seccion_id
      JOIN tb_periodos_academicos pca ON pca.id = sc.periodo_id
      WHERE m.estudiante_id = e.id
        AND m.is_active = 1
        AND sc.curso_id = pc.curso_id
        AND pca.es_actual = 1
  )
  AND NOT EXISTS (
      SELECT 1 FROM tb_secciones s
      WHERE s.periodo_id = p.id AND s.curso_id = pc.curso_id AND s.codigo = 'A'
  );

-- Matrículas históricas de la estudiante en esas secciones.
INSERT INTO tb_matriculas
    (estudiante_id, seccion_id, fecha_matricula, estado, observacion, is_active, created_by)
SELECT e.id, s.id, p.fecha_inicio, 'MATRICULADO', 'Matrícula histórica de demostración', 1, 'SISTEMA'
FROM tb_estudiantes e
JOIN tb_secciones s ON s.periodo_id IN (
        SELECT id FROM tb_periodos_academicos
        WHERE codigo IN ('2024-I', '2024-II', '2025-I', '2025-II', '2026-I')
    )
JOIN tb_periodos_academicos p ON p.id = s.periodo_id
JOIN tb_plan_cursos pc ON pc.curso_id = s.curso_id AND pc.is_active = 1
JOIN tb_planes_estudio pl ON pl.id = pc.plan_id AND pl.codigo = 'PLAN-IS-2026'
WHERE e.codigo = '2023-010482'
  AND s.codigo = 'A'
  AND s.is_active = 1
  AND s.created_by = 'SISTEMA'
  AND pc.ciclo BETWEEN 1 AND 5
  AND NOT EXISTS (
      SELECT 1 FROM tb_matriculas m
      WHERE m.estudiante_id = e.id AND m.seccion_id = s.id
  );

-- Actas cerradas para esas secciones.
INSERT INTO tb_actas
    (seccion_id, estado, fecha_cierre, cerrada_por, is_active, created_by)
SELECT s.id, 'CERRADA', CONCAT(p.fecha_fin, ' 18:00:00'), 'SISTEMA', 1, 'SISTEMA'
FROM tb_secciones s
JOIN tb_periodos_academicos p ON p.id = s.periodo_id
JOIN tb_matriculas m ON m.seccion_id = s.id AND m.is_active = 1
JOIN tb_estudiantes e ON e.id = m.estudiante_id AND e.codigo = '2023-010482'
WHERE p.codigo IN ('2024-I', '2024-II', '2025-I', '2025-II', '2026-I')
  AND s.codigo = 'A'
  AND s.created_by = 'SISTEMA'
  AND NOT EXISTS (SELECT 1 FROM tb_actas a WHERE a.seccion_id = s.id);

-- Resultado aprobado de la estudiante en cada acta histórica.
INSERT INTO tb_actas_detalle
    (acta_id, estudiante_id, promedio, aprobado, creditos, is_active, created_by)
SELECT a.id, e.id, 16.00 + MOD(s.curso_id, 4), 1, c.creditos, 1, 'SISTEMA'
FROM tb_actas a
JOIN tb_secciones s ON s.id = a.seccion_id
JOIN tb_periodos_academicos p ON p.id = s.periodo_id
JOIN tb_cursos c ON c.id = s.curso_id
JOIN tb_matriculas m ON m.seccion_id = s.id AND m.is_active = 1
JOIN tb_estudiantes e ON e.id = m.estudiante_id AND e.codigo = '2023-010482'
WHERE p.codigo IN ('2024-I', '2024-II', '2025-I', '2025-II', '2026-I')
  AND a.estado = 'CERRADA'
  AND NOT EXISTS (
      SELECT 1 FROM tb_actas_detalle d
      WHERE d.acta_id = a.id AND d.estudiante_id = e.id
  );

-- Sincroniza créditos y promedio con el historial recién creado.
UPDATE tb_estudiantes e
SET e.creditos_aprobados = (
        SELECT COALESCE(SUM(d.creditos), 0)
        FROM tb_actas_detalle d
        JOIN tb_actas a ON a.id = d.acta_id AND a.estado = 'CERRADA'
        WHERE d.estudiante_id = e.id AND d.aprobado = 1 AND d.is_active = 1
    ),
    e.promedio_ponderado = (
        SELECT COALESCE(ROUND(SUM(d.promedio * d.creditos) / NULLIF(SUM(d.creditos), 0), 2), 0)
        FROM tb_actas_detalle d
        JOIN tb_actas a ON a.id = d.acta_id AND a.estado = 'CERRADA'
        WHERE d.estudiante_id = e.id AND d.aprobado = 1 AND d.is_active = 1
    )
WHERE e.codigo = '2023-010482';
