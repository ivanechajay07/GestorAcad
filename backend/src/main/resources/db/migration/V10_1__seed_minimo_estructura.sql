-- ============================================================================
-- V10.1: seed mínimo de estructura académica.
--
-- La migración V11 crea la malla curricular de Ingeniería de Sistemas usando
-- plan_id = 1. En instalaciones provisionadas con database/*.sql ese plan ya
-- existe (los scripts de inicialización de MySQL se ejecutan antes de Flyway),
-- pero en una base vacía creada solo con Flyway no hay ninguna fila y V11
-- falla por la FK fk_plan_cursos_plan.
--
-- Este seed solo inserta las filas mínimas si no existen ni por id ni por su
-- clave natural. En bases existentes (incluidas las que ya están en V30) las
-- sentencias son no-op y no modifican datos.
-- ============================================================================

INSERT INTO tb_facultades (id, nombre, is_active, created_by)
SELECT 1, 'Facultad de Ingeniería', 1, 'MIGRACION'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM tb_facultades WHERE id = 1)
  AND NOT EXISTS (SELECT 1 FROM tb_facultades WHERE nombre = 'Facultad de Ingeniería');

INSERT INTO tb_carreras (id, facultad_id, nombre, is_active, created_by)
SELECT 1, 1, 'Ingeniería de Sistemas', 1, 'MIGRACION'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM tb_carreras WHERE id = 1)
  AND NOT EXISTS (SELECT 1 FROM tb_carreras WHERE nombre = 'Ingeniería de Sistemas')
  AND EXISTS (SELECT 1 FROM tb_facultades WHERE id = 1);

INSERT INTO tb_planes_estudio (id, carrera_id, codigo, nombre, anio, is_active, created_by)
SELECT 1, 1, 'PLAN-IS-2026', 'Plan de Estudios Ingeniería de Sistemas 2026', 2026, 1, 'MIGRACION'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM tb_planes_estudio WHERE id = 1)
  AND NOT EXISTS (SELECT 1 FROM tb_planes_estudio WHERE codigo = 'PLAN-IS-2026')
  AND EXISTS (SELECT 1 FROM tb_carreras WHERE id = 1);
