SET NAMES utf8mb4;
START TRANSACTION;

-- Completa especialidades de los 5 docentes del seed original.
INSERT IGNORE INTO tb_docente_especialidades
  (id, docente_id, nombre, area, nivel, institucion, anio, created_by, is_active)
VALUES
  (141, 6, 'Didáctica Universitaria', 'Educación', 'MAESTRIA', 'Universidad Nacional de Educación Enrique Guzmán y Valle', 2016, 'AUDITORIA', 1),
  (142, 6, 'Gestión del Talento Humano', 'Gestión', 'ESPECIALIDAD', 'ESAN Graduate School of Business', 2019, 'AUDITORIA', 1),
  (143, 7, 'Arquitectura de Software', 'Software', 'MAESTRIA', 'Pontificia Universidad Católica del Perú', 2018, 'AUDITORIA', 1),
  (144, 7, 'Inteligencia Artificial', 'Computación', 'DOCTORADO', 'Universidad Nacional de Ingeniería', 2022, 'AUDITORIA', 1),
  (145, 8, 'Salud Pública', 'Medicina Preventiva', 'MAESTRIA', 'Universidad Peruana Cayetano Heredia', 2017, 'AUDITORIA', 1),
  (146, 8, 'Epidemiología', 'Salud Pública', 'DOCTORADO', 'Universidad Nacional Mayor de San Marcos', 2021, 'AUDITORIA', 1),
  (147, 9, 'Derecho Constitucional', 'Derecho Público', 'DOCTORADO', 'Pontificia Universidad Católica del Perú', 2018, 'AUDITORIA', 1),
  (148, 9, 'Derechos Humanos', 'Derecho Público', 'MAESTRIA', 'Universidad Nacional Mayor de San Marcos', 2015, 'AUDITORIA', 1),
  (149, 10, 'Gestión de Organizaciones', 'Gestión', 'MAESTRIA', 'ESAN Graduate School of Business', 2016, 'AUDITORIA', 1),
  (150, 10, 'Administración Pública', 'Gestión Pública', 'ESPECIALIDAD', 'Universidad Nacional Mayor de San Marcos', 2020, 'AUDITORIA', 1);

-- Incorpora DER-101 a la malla vigente de Derecho.
INSERT IGNORE INTO tb_plan_cursos (plan_id, curso_id, ciclo, obligatorio, is_active, created_by)
VALUES (4, 4, 1, 1, 1, 'AUDITORIA');

COMMIT;
