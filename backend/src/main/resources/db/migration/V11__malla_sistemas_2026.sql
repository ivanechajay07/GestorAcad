-- Malla curricular completa del Plan de Estudios de Ingeniería de Sistemas 2026.
INSERT IGNORE INTO tb_cursos (codigo, nombre, creditos, horas_teoricas, horas_practicas, tipo, created_by) VALUES
('SIS-101', 'Introducción a la Ingeniería de Sistemas', 3, 2, 2, 'ESPECIFICO', 'SISTEMA'),
('ING-101', 'Introducción a la Programación', 4, 2, 4, 'ESPECIFICO', 'SISTEMA'),
('MAT-102', 'Matemática Discreta', 4, 3, 2, 'GENERAL', 'SISTEMA'),
('SIS-202', 'Programación Orientada a Objetos', 4, 2, 4, 'ESPECIFICO', 'SISTEMA'),
('MAT-201', 'Cálculo I', 4, 3, 2, 'GENERAL', 'SISTEMA'),
('FIS-101', 'Física I', 4, 3, 2, 'GENERAL', 'SISTEMA'),
('ING-102', 'Álgebra Lineal', 4, 3, 2, 'GENERAL', 'SISTEMA'),
('SIS-301', 'Base de Datos I', 4, 2, 4, 'ESPECIFICO', 'SISTEMA'),
('SIS-302', 'Arquitectura de Computadoras', 4, 3, 2, 'ESPECIFICO', 'SISTEMA'),
('SIS-303', 'Estructuras de Datos II', 4, 2, 4, 'ESPECIFICO', 'SISTEMA'),
('MAT-301', 'Estadística I', 4, 3, 2, 'GENERAL', 'SISTEMA'),
('COM-201', 'Comunicación II', 3, 2, 2, 'GENERAL', 'SISTEMA'),
('SIS-401', 'Base de Datos II', 4, 2, 4, 'ESPECIFICO', 'SISTEMA'),
('SIS-402', 'Sistemas Operativos', 4, 3, 2, 'ESPECIFICO', 'SISTEMA'),
('SIS-403', 'Redes I', 4, 2, 4, 'ESPECIFICO', 'SISTEMA'),
('MAT-401', 'Cálculo II', 4, 3, 2, 'GENERAL', 'SISTEMA'),
('ADM-201', 'Gestión de Procesos', 3, 2, 2, 'GENERAL', 'SISTEMA'),
('SIS-501', 'Ingeniería de Software I', 4, 2, 4, 'ESPECIFICO', 'SISTEMA'),
('SIS-502', 'Redes II', 4, 2, 4, 'ESPECIFICO', 'SISTEMA'),
('SIS-503', 'Análisis y Diseño de Sistemas', 4, 3, 2, 'ESPECIFICO', 'SISTEMA'),
('MAT-501', 'Estadística II', 4, 3, 2, 'GENERAL', 'SISTEMA'),
('SIS-504', 'Investigación de Operaciones', 4, 3, 2, 'ESPECIFICO', 'SISTEMA'),
('SIS-601', 'Ingeniería de Software II', 4, 2, 4, 'ESPECIFICO', 'SISTEMA'),
('SIS-602', 'Seguridad Informática', 4, 3, 2, 'ESPECIFICO', 'SISTEMA'),
('SIS-603', 'Inteligencia Artificial', 4, 2, 4, 'ESPECIFICO', 'SISTEMA'),
('SIS-604', 'Gestión de Proyectos TI', 4, 3, 2, 'ESPECIFICO', 'SISTEMA'),
('ADM-301', 'Emprendimiento', 3, 2, 2, 'GENERAL', 'SISTEMA'),
('SIS-701', 'Arquitectura de Software', 4, 3, 2, 'ESPECIFICO', 'SISTEMA'),
('SIS-702', 'Big Data', 4, 2, 4, 'ESPECIFICO', 'SISTEMA'),
('SIS-703', 'Computación en la Nube', 4, 3, 2, 'ESPECIFICO', 'SISTEMA'),
('SIS-704', 'Auditoría de Sistemas', 4, 3, 2, 'ESPECIFICO', 'SISTEMA'),
('SIS-705', 'Taller de Investigación', 3, 2, 2, 'ESPECIFICO', 'SISTEMA'),
('SIS-801', 'Desarrollo de Aplicaciones Móviles', 4, 2, 4, 'ESPECIFICO', 'SISTEMA'),
('SIS-802', 'DevOps y Automatización', 4, 2, 4, 'ESPECIFICO', 'SISTEMA'),
('SIS-803', 'Gobierno de TI', 4, 3, 2, 'ESPECIFICO', 'SISTEMA'),
('SIS-804', 'Ética Profesional', 3, 2, 2, 'GENERAL', 'SISTEMA'),
('SIS-805', 'Electivo I', 3, 2, 2, 'ELECTIVO', 'SISTEMA'),
('SIS-901', 'Proyecto de Tesis I', 4, 2, 4, 'ESPECIFICO', 'SISTEMA'),
('SIS-902', 'Transformación Digital', 4, 3, 2, 'ESPECIFICO', 'SISTEMA'),
('SIS-903', 'Electivo II', 3, 2, 2, 'ELECTIVO', 'SISTEMA'),
('SIS-904', 'Prácticas Preprofesionales', 4, 0, 8, 'ESPECIFICO', 'SISTEMA'),
('SIS-1001', 'Proyecto de Tesis II', 6, 2, 8, 'ESPECIFICO', 'SISTEMA'),
('SIS-1002', 'Seminario de Actualización', 3, 2, 2, 'ESPECIFICO', 'SISTEMA'),
('SIS-1003', 'Electivo III', 3, 2, 2, 'ELECTIVO', 'SISTEMA');

UPDATE tb_plan_cursos pc
JOIN tb_cursos c ON c.id = pc.curso_id
SET pc.ciclo = 2
WHERE pc.plan_id = 1 AND c.codigo = 'SIS-201';

INSERT INTO tb_plan_cursos (plan_id, curso_id, ciclo, obligatorio, created_by)
SELECT 1, c.id, d.ciclo, 1, 'SISTEMA'
FROM tb_cursos c
JOIN (
    SELECT 'SIS-101' AS codigo, 1 AS ciclo UNION ALL
    SELECT 'ING-101', 1 UNION ALL
    SELECT 'MAT-102', 1 UNION ALL
    SELECT 'SIS-202', 2 UNION ALL
    SELECT 'MAT-201', 2 UNION ALL
    SELECT 'FIS-101', 2 UNION ALL
    SELECT 'ING-102', 2 UNION ALL
    SELECT 'SIS-301', 3 UNION ALL
    SELECT 'SIS-302', 3 UNION ALL
    SELECT 'SIS-303', 3 UNION ALL
    SELECT 'MAT-301', 3 UNION ALL
    SELECT 'COM-201', 3 UNION ALL
    SELECT 'SIS-401', 4 UNION ALL
    SELECT 'SIS-402', 4 UNION ALL
    SELECT 'SIS-403', 4 UNION ALL
    SELECT 'MAT-401', 4 UNION ALL
    SELECT 'ADM-201', 4 UNION ALL
    SELECT 'SIS-501', 5 UNION ALL
    SELECT 'SIS-502', 5 UNION ALL
    SELECT 'SIS-503', 5 UNION ALL
    SELECT 'MAT-501', 5 UNION ALL
    SELECT 'SIS-504', 5 UNION ALL
    SELECT 'SIS-601', 6 UNION ALL
    SELECT 'SIS-602', 6 UNION ALL
    SELECT 'SIS-603', 6 UNION ALL
    SELECT 'SIS-604', 6 UNION ALL
    SELECT 'ADM-301', 6 UNION ALL
    SELECT 'SIS-701', 7 UNION ALL
    SELECT 'SIS-702', 7 UNION ALL
    SELECT 'SIS-703', 7 UNION ALL
    SELECT 'SIS-704', 7 UNION ALL
    SELECT 'SIS-705', 7 UNION ALL
    SELECT 'SIS-801', 8 UNION ALL
    SELECT 'SIS-802', 8 UNION ALL
    SELECT 'SIS-803', 8 UNION ALL
    SELECT 'SIS-804', 8 UNION ALL
    SELECT 'SIS-805', 8 UNION ALL
    SELECT 'SIS-901', 9 UNION ALL
    SELECT 'SIS-902', 9 UNION ALL
    SELECT 'SIS-903', 9 UNION ALL
    SELECT 'SIS-904', 9 UNION ALL
    SELECT 'SIS-1001', 10 UNION ALL
    SELECT 'SIS-1002', 10 UNION ALL
    SELECT 'SIS-1003', 10
) d ON d.codigo = c.codigo
WHERE NOT EXISTS (
    SELECT 1 FROM tb_plan_cursos pc
    WHERE pc.plan_id = 1 AND pc.curso_id = c.id
);

INSERT IGNORE INTO tb_curso_prerrequisitos (curso_id, prerrequisito_id, is_active, created_by)
SELECT c.id, p.id, 1, 'SISTEMA'
FROM (
    SELECT 'SIS-201' AS curso, 'SIS-101' AS prerrequisito UNION ALL
    SELECT 'SIS-301', 'SIS-201' UNION ALL
    SELECT 'SIS-302', 'SIS-101' UNION ALL
    SELECT 'SIS-303', 'SIS-201' UNION ALL
    SELECT 'SIS-401', 'SIS-301' UNION ALL
    SELECT 'SIS-402', 'SIS-302' UNION ALL
    SELECT 'SIS-403', 'SIS-302' UNION ALL
    SELECT 'SIS-501', 'SIS-202' UNION ALL
    SELECT 'SIS-503', 'SIS-201' UNION ALL
    SELECT 'SIS-601', 'SIS-501' UNION ALL
    SELECT 'SIS-701', 'SIS-601' UNION ALL
    SELECT 'SIS-801', 'SIS-601' UNION ALL
    SELECT 'SIS-901', 'SIS-705' UNION ALL
    SELECT 'SIS-1001', 'SIS-901'
) d
JOIN tb_cursos c ON c.codigo = d.curso
JOIN tb_cursos p ON p.codigo = d.prerrequisito;
