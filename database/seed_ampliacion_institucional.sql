-- ============================================================================
-- Seed de ampliación institucional
--   * 5.a facultad
--   * mallas completas para las 7 carreras
--   * 20 docentes nuevos (total 30) con 2 especialidades cada uno
--   * 10 alumnos nuevos (total 30)
-- Contraseñas:
--   docentes  -> docente123   (mismo hash bcrypt validado en el sistema)
--   alumnos   -> Alumno2026!  (mismo hash bcrypt validado en el sistema)
-- ============================================================================
SET NAMES utf8mb4;
START TRANSACTION;

-- ---------------------------------------------------------------------------
-- 1. Quinta facultad
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO tb_facultades (id, nombre, descripcion, created_by, is_active)
VALUES (5, 'Facultad de Educación y Humanidades',
        'Formación docente, investigación educativa y humanidades.', 'SEED', 1);

-- ---------------------------------------------------------------------------
-- 2. Planes de estudio para las carreras que aún no tenían malla
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO tb_planes_estudio
  (id, carrera_id, codigo, nombre, anio, descripcion, is_active, created_by)
VALUES
  (3, 2,  'PLAN-ADM-2026', 'Plan de Estudios Administración de Negocios Globales 2026', 2026, 'Malla curricular 2026', 1, 'SEED'),
  (4, 3,  'PLAN-DER-2026', 'Plan de Estudios Derecho y Ciencias Políticas 2026', 2026, 'Malla curricular 2026', 1, 'SEED'),
  (5, 5,  'PLAN-CIV-2026', 'Plan de Estudios Ingeniería Civil 2026', 2026, 'Malla curricular 2026', 1, 'SEED'),
  (6, 14, 'PLAN-SW-2026',  'Plan de Estudios Ingeniería de Software 2026', 2026, 'Malla curricular 2026', 1, 'SEED'),
  (7, 15, 'PLAN-CYB-2026', 'Plan de Estudios Ingeniería de Ciberseguridad 2026', 2026, 'Malla curricular 2026', 1, 'SEED');

-- ---------------------------------------------------------------------------
-- 3. Cursos de las mallas
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO tb_cursos
  (id, codigo, nombre, creditos, horas_teoricas, horas_practicas, tipo, descripcion, is_active, created_by)
VALUES
  -- Administración de Negocios Globales
  (1001, 'ADM2-101', 'Fundamentos de Administración', 3, 2, 2, 'GENERAL', 'Bases de la gestión organizacional.', 1, 'SEED'),
  (1002, 'ADM2-102', 'Contabilidad General', 4, 3, 2, 'ESPECIFICO', 'Registro y análisis de estados financieros.', 1, 'SEED'),
  (1003, 'ADM2-201', 'Microeconomía', 4, 3, 2, 'ESPECIFICO', 'Comportamiento de consumidores y empresas.', 1, 'SEED'),
  (1004, 'ADM2-202', 'Marketing Global', 3, 2, 2, 'ESPECIFICO', 'Estrategias de mercado internacional.', 1, 'SEED'),
  (1005, 'ADM2-301', 'Gestión Financiera', 4, 3, 2, 'ESPECIFICO', 'Decisiones de inversión y financiamiento.', 1, 'SEED'),
  (1006, 'ADM2-302', 'Comercio Internacional', 3, 2, 2, 'ESPECIFICO', 'Operaciones y normativa de comercio exterior.', 1, 'SEED'),
  (1007, 'ADM2-401', 'Gestión de Operaciones', 4, 3, 2, 'ESPECIFICO', 'Procesos productivos y cadena de suministro.', 1, 'SEED'),
  (1008, 'ADM2-402', 'Ética y Responsabilidad Social', 2, 2, 0, 'GENERAL', 'Ética profesional y sostenibilidad.', 1, 'SEED'),

  -- Derecho y Ciencias Políticas
  (1009, 'DER2-101', 'Teoría del Estado', 3, 2, 2, 'GENERAL', 'Fundamentos del Estado y sus instituciones.', 1, 'SEED'),
  (1010, 'DER2-102', 'Derecho Civil I', 4, 3, 2, 'ESPECIFICO', 'Personas, familia y patrimonio.', 1, 'SEED'),
  (1011, 'DER2-201', 'Derecho Penal I', 4, 3, 2, 'ESPECIFICO', 'Teoría del delito y penas.', 1, 'SEED'),
  (1012, 'DER2-202', 'Derecho Constitucional', 3, 2, 2, 'ESPECIFICO', 'Constitución y derechos fundamentales.', 1, 'SEED'),
  (1013, 'DER2-301', 'Derecho Laboral', 3, 2, 2, 'ESPECIFICO', 'Relaciones laborales y seguridad social.', 1, 'SEED'),
  (1014, 'DER2-302', 'Derecho Administrativo', 3, 2, 2, 'ESPECIFICO', 'Actividad administrativa y procedimiento.', 1, 'SEED'),
  (1015, 'DER2-401', 'Derecho Procesal Civil', 4, 3, 2, 'ESPECIFICO', 'Procesos y litigación civil.', 1, 'SEED'),
  (1016, 'DER2-402', 'Deontología Jurídica', 2, 2, 0, 'GENERAL', 'Ética y responsabilidad del abogado.', 1, 'SEED'),

  -- Ingeniería Civil
  (1017, 'CIV-101', 'Introducción a la Ingeniería Civil', 3, 2, 2, 'ESPECIFICO', 'Campo profesional y proyectos civiles.', 1, 'SEED'),
  (1018, 'CIV-102', 'Dibujo Técnico', 3, 1, 4, 'ESPECIFICO', 'Representación gráfica de proyectos.', 1, 'SEED'),
  (1019, 'CIV-201', 'Mecánica de Materiales', 4, 3, 2, 'ESPECIFICO', 'Esfuerzos y deformaciones en estructuras.', 1, 'SEED'),
  (1020, 'CIV-202', 'Topografía', 4, 2, 4, 'ESPECIFICO', 'Levantamientos y georreferenciación.', 1, 'SEED'),
  (1021, 'CIV-301', 'Hidráulica', 4, 3, 2, 'ESPECIFICO', 'Comportamiento de fluidos en obras civiles.', 1, 'SEED'),
  (1022, 'CIV-302', 'Análisis Estructural', 4, 3, 2, 'ESPECIFICO', 'Modelado y cálculo de estructuras.', 1, 'SEED'),
  (1023, 'CIV-401', 'Gestión de Proyectos de Construcción', 3, 2, 2, 'ESPECIFICO', 'Planificación y control de obras.', 1, 'SEED'),
  (1024, 'CIV-402', 'Impacto Ambiental', 2, 2, 0, 'GENERAL', 'Evaluación ambiental de proyectos.', 1, 'SEED'),

  -- Ingeniería de Software
  (1025, 'SW-101', 'Fundamentos de Ingeniería de Software', 3, 2, 2, 'ESPECIFICO', 'Ciclo de vida y buenas prácticas.', 1, 'SEED'),
  (1026, 'SW-102', 'Programación Web', 4, 2, 4, 'ESPECIFICO', 'Aplicaciones web modernas.', 1, 'SEED'),
  (1027, 'SW-201', 'Arquitectura de Software', 4, 3, 2, 'ESPECIFICO', 'Diseño de sistemas escalables.', 1, 'SEED'),
  (1028, 'SW-202', 'Bases de Datos Avanzadas', 4, 2, 4, 'ESPECIFICO', 'Modelado, optimización y datos distribuidos.', 1, 'SEED'),
  (1029, 'SW-301', 'Desarrollo de Aplicaciones Móviles', 4, 2, 4, 'ESPECIFICO', 'Aplicaciones móviles multiplataforma.', 1, 'SEED'),
  (1030, 'SW-302', 'Pruebas y Calidad de Software', 3, 2, 2, 'ESPECIFICO', 'Aseguramiento de calidad y pruebas.', 1, 'SEED'),
  (1031, 'SW-401', 'DevOps y Cloud', 4, 2, 4, 'ESPECIFICO', 'Integración, despliegue y nube.', 1, 'SEED'),
  (1032, 'SW-402', 'Gestión de Proyectos de Software', 3, 2, 2, 'ESPECIFICO', 'Planificación ágil de proyectos.', 1, 'SEED'),

  -- Ingeniería de Ciberseguridad
  (1033, 'CYB-101', 'Fundamentos de Ciberseguridad', 3, 2, 2, 'ESPECIFICO', 'Principios de seguridad de la información.', 1, 'SEED'),
  (1034, 'CYB-102', 'Redes y Protocolos', 4, 3, 2, 'ESPECIFICO', 'Arquitecturas y protocolos de red.', 1, 'SEED'),
  (1035, 'CYB-201', 'Criptografía Aplicada', 4, 3, 2, 'ESPECIFICO', 'Cifrado y protección de datos.', 1, 'SEED'),
  (1036, 'CYB-202', 'Seguridad de Sistemas Operativos', 3, 2, 2, 'ESPECIFICO', 'Endurecimiento y control de accesos.', 1, 'SEED'),
  (1037, 'CYB-301', 'Hacking Ético', 4, 2, 4, 'ESPECIFICO', 'Pruebas de penetración controladas.', 1, 'SEED'),
  (1038, 'CYB-302', 'Forense Digital', 3, 2, 2, 'ESPECIFICO', 'Análisis de evidencias digitales.', 1, 'SEED'),
  (1039, 'CYB-401', 'Seguridad en la Nube', 4, 2, 4, 'ESPECIFICO', 'Protección de entornos cloud.', 1, 'SEED'),
  (1040, 'CYB-402', 'Normativa y Auditoría de Seguridad', 3, 2, 2, 'ESPECIFICO', 'Cumplimiento y auditoría de seguridad.', 1, 'SEED'),

  -- Medicina Humana (completa la malla existente)
  (1041, 'MED-101', 'Anatomía Humana I', 5, 3, 4, 'ESPECIFICO', 'Estructura del cuerpo humano.', 1, 'SEED'),
  (1042, 'MED-102', 'Histología', 4, 2, 4, 'ESPECIFICO', 'Tejidos y microanatomía.', 1, 'SEED'),
  (1043, 'MED-201', 'Fisiología Humana', 5, 3, 4, 'ESPECIFICO', 'Funciones de los sistemas corporales.', 1, 'SEED'),
  (1044, 'MED-202', 'Bioquímica Médica', 4, 3, 2, 'ESPECIFICO', 'Procesos bioquímicos y clínicos.', 1, 'SEED'),
  (1045, 'MED-301', 'Farmacología', 4, 3, 2, 'ESPECIFICO', 'Fármacos y terapéutica.', 1, 'SEED'),
  (1046, 'MED-302', 'Semiología Médica', 3, 2, 2, 'ESPECIFICO', 'Signos, síntomas y examen clínico.', 1, 'SEED');

-- ---------------------------------------------------------------------------
-- 4. Asignación de cursos a las mallas
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO tb_plan_cursos (plan_id, curso_id, ciclo, obligatorio, is_active, created_by)
VALUES
  (3, 1001, 1, 1, 1, 'SEED'), (3, 1002, 1, 1, 1, 'SEED'),
  (3, 1003, 2, 1, 1, 'SEED'), (3, 1004, 2, 1, 1, 'SEED'),
  (3, 1005, 3, 1, 1, 'SEED'), (3, 1006, 3, 1, 1, 'SEED'),
  (3, 1007, 4, 1, 1, 'SEED'), (3, 1008, 4, 1, 1, 'SEED'),

  (4, 1009, 1, 1, 1, 'SEED'), (4, 1010, 1, 1, 1, 'SEED'),
  (4, 1011, 2, 1, 1, 'SEED'), (4, 1012, 2, 1, 1, 'SEED'),
  (4, 1013, 3, 1, 1, 'SEED'), (4, 1014, 3, 1, 1, 'SEED'),
  (4, 1015, 4, 1, 1, 'SEED'), (4, 1016, 4, 1, 1, 'SEED'),

  (5, 1017, 1, 1, 1, 'SEED'), (5, 1018, 1, 1, 1, 'SEED'),
  (5, 1019, 2, 1, 1, 'SEED'), (5, 1020, 2, 1, 1, 'SEED'),
  (5, 1021, 3, 1, 1, 'SEED'), (5, 1022, 3, 1, 1, 'SEED'),
  (5, 1023, 4, 1, 1, 'SEED'), (5, 1024, 4, 1, 1, 'SEED'),

  (6, 1025, 1, 1, 1, 'SEED'), (6, 1026, 1, 1, 1, 'SEED'),
  (6, 1027, 2, 1, 1, 'SEED'), (6, 1028, 2, 1, 1, 'SEED'),
  (6, 1029, 3, 1, 1, 'SEED'), (6, 1030, 3, 1, 1, 'SEED'),
  (6, 1031, 4, 1, 1, 'SEED'), (6, 1032, 4, 1, 1, 'SEED'),

  (7, 1033, 1, 1, 1, 'SEED'), (7, 1034, 1, 1, 1, 'SEED'),
  (7, 1035, 2, 1, 1, 'SEED'), (7, 1036, 2, 1, 1, 'SEED'),
  (7, 1037, 3, 1, 1, 'SEED'), (7, 1038, 3, 1, 1, 'SEED'),
  (7, 1039, 4, 1, 1, 'SEED'), (7, 1040, 4, 1, 1, 'SEED'),

  (2, 1041, 1, 1, 1, 'SEED'), (2, 1042, 1, 1, 1, 'SEED'),
  (2, 1043, 2, 1, 1, 'SEED'), (2, 1044, 2, 1, 1, 'SEED'),
  (2, 1045, 3, 1, 1, 'SEED'), (2, 1046, 3, 1, 1, 'SEED');

-- ---------------------------------------------------------------------------
-- 5. Cuentas de los 20 docentes nuevos
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO tb_usuarios
  (id, username, email, password_hash, nombre, apellido, telefono, departamento, created_by, is_active)
VALUES
  (1001, 'jorge.quispe',      'docente.jorge.quispe@gestoracad.edu',      '$2a$10$7VFqzCPyxLNLf78UUyBd5erXJcClElKQ43wW8osAZRjloHuLjN/3G', 'Jorge Luis',   'Quispe Mamani',       '+51 951100101', 'Ingeniería de Software', 'SEED', 1),
  (1002, 'patricia.rojas',    'docente.patricia.rojas@gestoracad.edu',    '$2a$10$7VFqzCPyxLNLf78UUyBd5erXJcClElKQ43wW8osAZRjloHuLjN/3G', 'Patricia Elena','Rojas Salazar',       '+51 951100102', 'Ingeniería Civil', 'SEED', 1),
  (1003, 'marco.delgado',     'docente.marco.delgado@gestoracad.edu',     '$2a$10$7VFqzCPyxLNLf78UUyBd5erXJcClElKQ43wW8osAZRjloHuLjN/3G', 'Marco Antonio', 'Delgado Paredes',    '+51 951100103', 'Ciencias de la Computación', 'SEED', 1),
  (1004, 'sandra.cardenas',   'docente.sandra.cardenas@gestoracad.edu',   '$2a$10$7VFqzCPyxLNLf78UUyBd5erXJcClElKQ43wW8osAZRjloHuLjN/3G', 'Sandra Milagros','Cárdenas León',     '+51 951100104', 'Ingeniería de Software', 'SEED', 1),
  (1005, 'rosa.huaman',       'docente.rosa.huaman@gestoracad.edu',       '$2a$10$7VFqzCPyxLNLf78UUyBd5erXJcClElKQ43wW8osAZRjloHuLjN/3G', 'Rosa María',   'Huamán Flores',      '+51 951100105', 'Ciencias Biomédicas', 'SEED', 1),
  (1006, 'carlos.mendoza',    'docente.carlos.mendoza@gestoracad.edu',    '$2a$10$7VFqzCPyxLNLf78UUyBd5erXJcClElKQ43wW8osAZRjloHuLjN/3G', 'Carlos Enrique','Mendoza Ríos',       '+51 951100106', 'Fisiología', 'SEED', 1),
  (1007, 'ana.torres',        'docente.ana.torres@gestoracad.edu',        '$2a$10$7VFqzCPyxLNLf78UUyBd5erXJcClElKQ43wW8osAZRjloHuLjN/3G', 'Ana Lucía',    'Torres Valdivia',    '+51 951100107', 'Salud Pública', 'SEED', 1),
  (1008, 'luis.chavez',       'docente.luis.chavez@gestoracad.edu',       '$2a$10$7VFqzCPyxLNLf78UUyBd5erXJcClElKQ43wW8osAZRjloHuLjN/3G', 'Luis Alberto', 'Chávez Rojas',       '+51 951100108', 'Medicina Interna', 'SEED', 1),
  (1009, 'veronica.salas',    'docente.veronica.salas@gestoracad.edu',    '$2a$10$7VFqzCPyxLNLf78UUyBd5erXJcClElKQ43wW8osAZRjloHuLjN/3G', 'Verónica Isabel','Salas Ruiz',        '+51 951100109', 'Finanzas', 'SEED', 1),
  (1010, 'ricardo.ponce',     'docente.ricardo.ponce@gestoracad.edu',     '$2a$10$7VFqzCPyxLNLf78UUyBd5erXJcClElKQ43wW8osAZRjloHuLjN/3G', 'Ricardo Andrés','Ponce Aguilar',      '+51 951100110', 'Marketing', 'SEED', 1),
  (1011, 'claudia.nunez',     'docente.claudia.nunez@gestoracad.edu',     '$2a$10$7VFqzCPyxLNLf78UUyBd5erXJcClElKQ43wW8osAZRjloHuLjN/3G', 'Claudia Beatriz','Núñez Vega',        '+51 951100111', 'Contabilidad', 'SEED', 1),
  (1012, 'fernando.gutierrez','docente.fernando.gutierrez@gestoracad.edu','$2a$10$7VFqzCPyxLNLf78UUyBd5erXJcClElKQ43wW8osAZRjloHuLjN/3G', 'Fernando José','Gutiérrez León',      '+51 951100112', 'Economía', 'SEED', 1),
  (1013, 'alberto.vega',      'docente.alberto.vega@gestoracad.edu',      '$2a$10$7VFqzCPyxLNLf78UUyBd5erXJcClElKQ43wW8osAZRjloHuLjN/3G', 'Alberto Manuel','Vega Cárdenas',      '+51 951100113', 'Derecho Público', 'SEED', 1),
  (1014, 'monica.rios',       'docente.monica.rios@gestoracad.edu',       '$2a$10$7VFqzCPyxLNLf78UUyBd5erXJcClElKQ43wW8osAZRjloHuLjN/3G', 'Mónica Cecilia','Ríos Herrera',       '+51 951100114', 'Derecho Privado', 'SEED', 1),
  (1015, 'pablo.castro',      'docente.pablo.castro@gestoracad.edu',      '$2a$10$7VFqzCPyxLNLf78UUyBd5erXJcClElKQ43wW8osAZRjloHuLjN/3G', 'Pablo Sebastián','Castro Mendoza',    '+51 951100115', 'Ciencias Penales', 'SEED', 1),
  (1016, 'elena.vargas',      'docente.elena.vargas@gestoracad.edu',      '$2a$10$7VFqzCPyxLNLf78UUyBd5erXJcClElKQ43wW8osAZRjloHuLjN/3G', 'Elena Patricia','Vargas Loayza',      '+51 951100116', 'Derecho Social', 'SEED', 1),
  (1017, 'teresa.ramos',      'docente.teresa.ramos@gestoracad.edu',      '$2a$10$7VFqzCPyxLNLf78UUyBd5erXJcClElKQ43wW8osAZRjloHuLjN/3G', 'Teresa de Jesús','Ramos Quispe',     '+51 951100117', 'Educación', 'SEED', 1),
  (1018, 'hugo.paredes',      'docente.hugo.paredes@gestoracad.edu',      '$2a$10$7VFqzCPyxLNLf78UUyBd5erXJcClElKQ43wW8osAZRjloHuLjN/3G', 'Hugo Ernesto', 'Paredes Salinas',    '+51 951100118', 'Investigación', 'SEED', 1),
  (1019, 'karina.soto',       'docente.karina.soto@gestoracad.edu',       '$2a$10$7VFqzCPyxLNLf78UUyBd5erXJcClElKQ43wW8osAZRjloHuLjN/3G', 'Karina Alejandra','Soto Delgado',     '+51 951100119', 'Tecnología Educativa', 'SEED', 1),
  (1020, 'daniela.cabrera',   'docente.daniela.cabrera@gestoracad.edu',   '$2a$10$7VFqzCPyxLNLf78UUyBd5erXJcClElKQ43wW8osAZRjloHuLjN/3G', 'Daniela Fernanda','Cabrera Rojas',    '+51 951100120', 'Humanidades', 'SEED', 1);

INSERT IGNORE INTO tb_usuario_rol (usuario_id, rol_id, asignado_por)
SELECT id, 2, 'SEED' FROM tb_usuarios WHERE id BETWEEN 1001 AND 1020;

-- ---------------------------------------------------------------------------
-- 6. Fichas de docentes
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO tb_docentes
  (id, usuario_id, codigo, nombres, apellidos, documento_identidad, email, telefono,
   grado_academico, titulo_profesional, categoria, dedicacion, facultad_id, departamento,
   especialidad_principal, fecha_nacimiento, fecha_ingreso, direccion, created_by, is_active)
VALUES
  (101, 1001, 'DOC-202606', 'Jorge Luis', 'Quispe Mamani', '45100001', 'docente.jorge.quispe@gestoracad.edu', '+51 951100101', 'Doctor en Ingeniería de Software', 'Ingeniero de Sistemas', 'PRINCIPAL', 'DEDICACION_EXCLUSIVA', 1, 'Ingeniería de Software', 'Ingeniería de Software', '1980-04-12', '2016-03-01', 'Av. Universitaria 120, Lima', 'SEED', 1),
  (102, 1002, 'DOC-202607', 'Patricia Elena', 'Rojas Salazar', '45100002', 'docente.patricia.rojas@gestoracad.edu', '+51 951100102', 'Magíster en Ingeniería Estructural', 'Ingeniera Civil', 'ASOCIADO', 'TIEMPO_COMPLETO', 1, 'Ingeniería Civil', 'Ingeniería Estructural', '1983-09-23', '2018-03-01', 'Av. Arequipa 455, Lima', 'SEED', 1),
  (103, 1003, 'DOC-202608', 'Marco Antonio', 'Delgado Paredes', '45100003', 'docente.marco.delgado@gestoracad.edu', '+51 951100103', 'Magíster en Redes y Ciberseguridad', 'Ingeniero de Sistemas', 'CONTRATADO', 'TIEMPO_COMPLETO', 1, 'Ciencias de la Computación', 'Redes y Comunicaciones', '1986-01-17', '2020-08-15', 'Calle Los Olivos 230, Lima', 'SEED', 1),
  (104, 1004, 'DOC-202609', 'Sandra Milagros', 'Cárdenas León', '45100004', 'docente.sandra.cardenas@gestoracad.edu', '+51 951100104', 'Magíster en Arquitectura de Software', 'Ingeniera de Software', 'ASOCIADO', 'TIEMPO_COMPLETO', 1, 'Ingeniería de Software', 'Arquitectura de Software', '1985-06-08', '2019-03-01', 'Jr. Puno 780, Lima', 'SEED', 1),
  (105, 1005, 'DOC-202610', 'Rosa María', 'Huamán Flores', '45100005', 'docente.rosa.huaman@gestoracad.edu', '+51 951100105', 'Doctora en Ciencias Biomédicas', 'Médico Cirujano', 'PRINCIPAL', 'DEDICACION_EXCLUSIVA', 2, 'Ciencias Biomédicas', 'Anatomía Humana', '1978-11-02', '2012-03-01', 'Av. Brasil 1120, Lima', 'SEED', 1),
  (106, 1006, 'DOC-202611', 'Carlos Enrique', 'Mendoza Ríos', '45100006', 'docente.carlos.mendoza@gestoracad.edu', '+51 951100106', 'Magíster en Fisiología Humana', 'Médico Cirujano', 'ASOCIADO', 'TIEMPO_COMPLETO', 2, 'Fisiología', 'Fisiología Humana', '1981-07-19', '2015-03-01', 'Av. Salaverry 900, Lima', 'SEED', 1),
  (107, 1007, 'DOC-202612', 'Ana Lucía', 'Torres Valdivia', '45100007', 'docente.ana.torres@gestoracad.edu', '+51 951100107', 'Doctora en Salud Pública', 'Médico Cirujano', 'PRINCIPAL', 'TIEMPO_COMPLETO', 2, 'Salud Pública', 'Salud Pública', '1979-02-25', '2011-03-01', 'Calle Salud 345, Lima', 'SEED', 1),
  (108, 1008, 'DOC-202613', 'Luis Alberto', 'Chávez Rojas', '45100008', 'docente.luis.chavez@gestoracad.edu', '+51 951100108', 'Especialista en Medicina Interna', 'Médico Cirujano', 'CONTRATADO', 'TIEMPO_PARCIAL', 2, 'Medicina Interna', 'Semiología Médica', '1984-12-03', '2017-08-01', 'Av. Grau 670, Lima', 'SEED', 1),
  (109, 1009, 'DOC-202614', 'Verónica Isabel', 'Salas Ruiz', '45100009', 'docente.veronica.salas@gestoracad.edu', '+51 951100109', 'Magíster en Finanzas Corporativas', 'Administradora', 'ASOCIADO', 'TIEMPO_COMPLETO', 3, 'Finanzas', 'Finanzas Corporativas', '1982-05-14', '2016-03-01', 'Av. Javier Prado 1500, Lima', 'SEED', 1),
  (110, 1010, 'DOC-202615', 'Ricardo Andrés', 'Ponce Aguilar', '45100010', 'docente.ricardo.ponce@gestoracad.edu', '+51 951100110', 'Magíster en Marketing Global', 'Administrador', 'CONTRATADO', 'TIEMPO_COMPLETO', 3, 'Marketing', 'Marketing Global', '1987-08-21', '2019-03-01', 'Calle Comercio 210, Lima', 'SEED', 1),
  (111, 1011, 'DOC-202616', 'Claudia Beatriz', 'Núñez Vega', '45100011', 'docente.claudia.nunez@gestoracad.edu', '+51 951100111', 'Magíster en Auditoría', 'Contadora Pública', 'ASOCIADO', 'TIEMPO_COMPLETO', 3, 'Contabilidad', 'Contabilidad', '1980-10-30', '2014-03-01', 'Av. Colonial 890, Lima', 'SEED', 1),
  (112, 1012, 'DOC-202617', 'Fernando José', 'Gutiérrez León', '45100012', 'docente.fernando.gutierrez@gestoracad.edu', '+51 951100112', 'Doctor en Economía', 'Economista', 'PRINCIPAL', 'DEDICACION_EXCLUSIVA', 3, 'Economía', 'Microeconomía', '1977-03-06', '2010-03-01', 'Av. San Felipe 720, Lima', 'SEED', 1),
  (113, 1013, 'DOC-202618', 'Alberto Manuel', 'Vega Cárdenas', '45100013', 'docente.alberto.vega@gestoracad.edu', '+51 951100113', 'Doctor en Derecho Constitucional', 'Abogado', 'PRINCIPAL', 'TIEMPO_COMPLETO', 4, 'Derecho Público', 'Derecho Constitucional', '1976-09-11', '2009-03-01', 'Jr. Junín 450, Lima', 'SEED', 1),
  (114, 1014, 'DOC-202619', 'Mónica Cecilia', 'Ríos Herrera', '45100014', 'docente.monica.rios@gestoracad.edu', '+51 951100114', 'Magíster en Derecho Civil', 'Abogada', 'ASOCIADO', 'TIEMPO_COMPLETO', 4, 'Derecho Privado', 'Derecho Civil', '1982-01-28', '2015-03-01', 'Av. Paseo de la República 320, Lima', 'SEED', 1),
  (115, 1015, 'DOC-202620', 'Pablo Sebastián', 'Castro Mendoza', '45100015', 'docente.pablo.castro@gestoracad.edu', '+51 951100115', 'Magíster en Derecho Penal', 'Abogado', 'CONTRATADO', 'TIEMPO_COMPLETO', 4, 'Ciencias Penales', 'Derecho Penal', '1985-04-09', '2018-03-01', 'Calle Libertad 560, Lima', 'SEED', 1),
  (116, 1016, 'DOC-202621', 'Elena Patricia', 'Vargas Loayza', '45100016', 'docente.elena.vargas@gestoracad.edu', '+51 951100116', 'Especialista en Derecho Laboral', 'Abogada', 'CONTRATADO', 'TIEMPO_PARCIAL', 4, 'Derecho Social', 'Derecho Laboral', '1988-11-15', '2020-03-01', 'Av. Bolivia 780, Lima', 'SEED', 1),
  (117, 1017, 'DOC-202622', 'Teresa de Jesús', 'Ramos Quispe', '45100017', 'docente.teresa.ramos@gestoracad.edu', '+51 951100117', 'Doctora en Educación', 'Licenciada en Educación', 'PRINCIPAL', 'DEDICACION_EXCLUSIVA', 5, 'Educación', 'Didáctica Universitaria', '1975-12-08', '2008-03-01', 'Av. La Cantuta 120, Lima', 'SEED', 1),
  (118, 1018, 'DOC-202623', 'Hugo Ernesto', 'Paredes Salinas', '45100018', 'docente.hugo.paredes@gestoracad.edu', '+51 951100118', 'Doctor en Metodología de la Investigación', 'Licenciado en Educación', 'ASOCIADO', 'TIEMPO_COMPLETO', 5, 'Investigación', 'Investigación Científica', '1979-06-17', '2013-03-01', 'Calle Investigadores 240, Lima', 'SEED', 1),
  (119, 1019, 'DOC-202624', 'Karina Alejandra', 'Soto Delgado', '45100019', 'docente.karina.soto@gestoracad.edu', '+51 951100119', 'Magíster en Tecnología Educativa', 'Licenciada en Educación', 'CONTRATADO', 'TIEMPO_COMPLETO', 5, 'Tecnología Educativa', 'Tecnología Educativa', '1986-02-20', '2019-03-01', 'Av. Digital 450, Lima', 'SEED', 1),
  (120, 1020, 'DOC-202625', 'Daniela Fernanda', 'Cabrera Rojas', '45100020', 'docente.daniela.cabrera@gestoracad.edu', '+51 951100120', 'Doctora en Humanidades', 'Licenciada en Lingüística', 'ASOCIADO', 'TIEMPO_COMPLETO', 5, 'Humanidades', 'Lingüística', '1981-08-04', '2014-03-01', 'Jr. Letras 310, Lima', 'SEED', 1);

-- ---------------------------------------------------------------------------
-- 7. Especialidades académicas de cada docente
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO tb_docente_especialidades
  (id, docente_id, nombre, area, nivel, institucion, anio, created_by, is_active)
VALUES
  (101, 101, 'Ingeniería de Software', 'Tecnología', 'MAESTRIA', 'Universidad Nacional de Ingeniería', 2018, 'SEED', 1),
  (102, 101, 'Inteligencia Artificial', 'Computación', 'DOCTORADO', 'Pontificia Universidad Católica del Perú', 2022, 'SEED', 1),
  (103, 102, 'Ingeniería Estructural', 'Ingeniería Civil', 'MAESTRIA', 'Universidad Nacional de Ingeniería', 2017, 'SEED', 1),
  (104, 102, 'Gestión de Proyectos', 'Gestión', 'ESPECIALIDAD', 'Universidad Peruana de Ciencias Aplicadas', 2020, 'SEED', 1),
  (105, 103, 'Redes y Comunicaciones', 'Telecomunicaciones', 'MAESTRIA', 'Universidad Nacional de Ingeniería', 2019, 'SEED', 1),
  (106, 103, 'Ciberseguridad', 'Seguridad Informática', 'ESPECIALIDAD', 'ESAN Graduate School of Business', 2021, 'SEED', 1),
  (107, 104, 'Arquitectura de Software', 'Software', 'MAESTRIA', 'Pontificia Universidad Católica del Perú', 2018, 'SEED', 1),
  (108, 104, 'Bases de Datos', 'Datos', 'ESPECIALIDAD', 'Universidad Nacional de Ingeniería', 2020, 'SEED', 1),
  (109, 105, 'Anatomía Humana', 'Ciencias Biomédicas', 'DOCTORADO', 'Universidad Nacional Mayor de San Marcos', 2016, 'SEED', 1),
  (110, 105, 'Histología', 'Ciencias Biomédicas', 'MAESTRIA', 'Universidad Nacional Mayor de San Marcos', 2012, 'SEED', 1),
  (111, 106, 'Fisiología Humana', 'Ciencias Biomédicas', 'DOCTORADO', 'Universidad Peruana Cayetano Heredia', 2019, 'SEED', 1),
  (112, 106, 'Farmacología', 'Farmacia', 'MAESTRIA', 'Universidad Nacional Mayor de San Marcos', 2015, 'SEED', 1),
  (113, 107, 'Salud Pública', 'Medicina Preventiva', 'MAESTRIA', 'Universidad Peruana Cayetano Heredia', 2014, 'SEED', 1),
  (114, 107, 'Epidemiología', 'Salud Pública', 'DOCTORADO', 'Universidad Nacional Mayor de San Marcos', 2020, 'SEED', 1),
  (115, 108, 'Semiología Médica', 'Clínica', 'ESPECIALIDAD', 'Universidad Nacional Mayor de San Marcos', 2013, 'SEED', 1),
  (116, 108, 'Medicina Interna', 'Clínica', 'ESPECIALIDAD', 'Universidad Peruana Cayetano Heredia', 2016, 'SEED', 1),
  (117, 109, 'Finanzas Corporativas', 'Finanzas', 'MAESTRIA', 'ESAN Graduate School of Business', 2017, 'SEED', 1),
  (118, 109, 'Gestión Financiera', 'Finanzas', 'ESPECIALIDAD', 'Universidad Peruana de Ciencias Aplicadas', 2019, 'SEED', 1),
  (119, 110, 'Marketing Global', 'Marketing', 'MAESTRIA', 'ESAN Graduate School of Business', 2018, 'SEED', 1),
  (120, 110, 'Comercio Internacional', 'Negocios', 'ESPECIALIDAD', 'Universidad San Ignacio de Loyola', 2020, 'SEED', 1),
  (121, 111, 'Contabilidad', 'Contabilidad', 'MAESTRIA', 'Pontificia Universidad Católica del Perú', 2015, 'SEED', 1),
  (122, 111, 'Auditoría', 'Auditoría', 'ESPECIALIDAD', 'Universidad Nacional Mayor de San Marcos', 2018, 'SEED', 1),
  (123, 112, 'Microeconomía', 'Economía', 'DOCTORADO', 'Pontificia Universidad Católica del Perú', 2016, 'SEED', 1),
  (124, 112, 'Gestión de Operaciones', 'Operaciones', 'MAESTRIA', 'ESAN Graduate School of Business', 2019, 'SEED', 1),
  (125, 113, 'Derecho Constitucional', 'Derecho Público', 'DOCTORADO', 'Pontificia Universidad Católica del Perú', 2015, 'SEED', 1),
  (126, 113, 'Teoría del Estado', 'Derecho Público', 'MAESTRIA', 'Universidad Nacional Mayor de San Marcos', 2011, 'SEED', 1),
  (127, 114, 'Derecho Civil', 'Derecho Privado', 'MAESTRIA', 'Pontificia Universidad Católica del Perú', 2014, 'SEED', 1),
  (128, 114, 'Derecho Procesal Civil', 'Litigación', 'ESPECIALIDAD', 'Universidad Peruana de Ciencias Aplicadas', 2018, 'SEED', 1),
  (129, 115, 'Derecho Penal', 'Derecho Público', 'MAESTRIA', 'Universidad Nacional Mayor de San Marcos', 2016, 'SEED', 1),
  (130, 115, 'Criminología', 'Ciencias Penales', 'DOCTORADO', 'Pontificia Universidad Católica del Perú', 2021, 'SEED', 1),
  (131, 116, 'Derecho Laboral', 'Derecho Social', 'ESPECIALIDAD', 'Pontificia Universidad Católica del Perú', 2017, 'SEED', 1),
  (132, 116, 'Derecho Administrativo', 'Derecho Público', 'MAESTRIA', 'Universidad Nacional Mayor de San Marcos', 2019, 'SEED', 1),
  (133, 117, 'Didáctica Universitaria', 'Educación', 'MAESTRIA', 'Universidad Nacional de Educación Enrique Guzmán y Valle', 2015, 'SEED', 1),
  (134, 117, 'Pedagogía', 'Educación', 'DOCTORADO', 'Pontificia Universidad Católica del Perú', 2020, 'SEED', 1),
  (135, 118, 'Investigación Científica', 'Metodología', 'DOCTORADO', 'Universidad Nacional Mayor de San Marcos', 2018, 'SEED', 1),
  (136, 118, 'Metodología de la Investigación', 'Educación', 'MAESTRIA', 'Universidad Nacional de Educación Enrique Guzmán y Valle', 2014, 'SEED', 1),
  (137, 119, 'Tecnología Educativa', 'Educación', 'MAESTRIA', 'Universidad Peruana de Ciencias Aplicadas', 2019, 'SEED', 1),
  (138, 119, 'Competencias Digitales', 'Tecnología', 'ESPECIALIDAD', 'Universidad Nacional de Ingeniería', 2021, 'SEED', 1),
  (139, 120, 'Lingüística', 'Humanidades', 'DOCTORADO', 'Pontificia Universidad Católica del Perú', 2017, 'SEED', 1),
  (140, 120, 'Comunicación Académica', 'Humanidades', 'MAESTRIA', 'Universidad Nacional Mayor de San Marcos', 2013, 'SEED', 1);

-- ---------------------------------------------------------------------------
-- 8. Cuentas de los 10 alumnos nuevos (total 30)
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO tb_usuarios
  (id, username, email, password_hash, nombre, apellido, telefono, departamento, created_by, is_active)
VALUES
  (1021, 'estudiante.camila.flores',     'estudiante.camila.flores@gestoracad.edu',     '$2a$10$Z3CqD/m/Ur1sf4XjB1/8ye/LsVCk9PF.UnnkUNcZ98Kf8I0wfQQBy', 'Camila Alejandra', 'Flores Quispe',   '+51 952100101', 'Ingeniería de Sistemas', 'SEED', 1),
  (1022, 'estudiante.sebastian.rojas',   'estudiante.sebastian.rojas@gestoracad.edu',   '$2a$10$Z3CqD/m/Ur1sf4XjB1/8ye/LsVCk9PF.UnnkUNcZ98Kf8I0wfQQBy', 'Sebastián Mateo',  'Rojas Huamán',    '+51 952100102', 'Ingeniería de Software', 'SEED', 1),
  (1023, 'estudiante.valeria.salazar',   'estudiante.valeria.salazar@gestoracad.edu',   '$2a$10$Z3CqD/m/Ur1sf4XjB1/8ye/LsVCk9PF.UnnkUNcZ98Kf8I0wfQQBy', 'Valeria Nicole',   'Salazar Paredes', '+51 952100103', 'Ingeniería de Ciberseguridad', 'SEED', 1),
  (1024, 'estudiante.diego.mendoza',     'estudiante.diego.mendoza@gestoracad.edu',     '$2a$10$Z3CqD/m/Ur1sf4XjB1/8ye/LsVCk9PF.UnnkUNcZ98Kf8I0wfQQBy', 'Diego Alonso',     'Mendoza Cárdenas','+51 952100104', 'Ingeniería Civil', 'SEED', 1),
  (1025, 'estudiante.ariana.torres',     'estudiante.ariana.torres@gestoracad.edu',     '$2a$10$Z3CqD/m/Ur1sf4XjB1/8ye/LsVCk9PF.UnnkUNcZ98Kf8I0wfQQBy', 'Ariana Belén',     'Torres Ríos',     '+51 952100105', 'Administración', 'SEED', 1),
  (1026, 'estudiante.joaquin.gutierrez', 'estudiante.joaquin.gutierrez@gestoracad.edu', '$2a$10$Z3CqD/m/Ur1sf4XjB1/8ye/LsVCk9PF.UnnkUNcZ98Kf8I0wfQQBy', 'Joaquín Esteban',  'Gutiérrez León',  '+51 952100106', 'Derecho', 'SEED', 1),
  (1027, 'estudiante.luciana.vega',      'estudiante.luciana.vega@gestoracad.edu',      '$2a$10$Z3CqD/m/Ur1sf4XjB1/8ye/LsVCk9PF.UnnkUNcZ98Kf8I0wfQQBy', 'Luciana Fernanda', 'Vega Castro',     '+51 952100107', 'Medicina Humana', 'SEED', 1),
  (1028, 'estudiante.rodrigo.paredes',   'estudiante.rodrigo.paredes@gestoracad.edu',   '$2a$10$Z3CqD/m/Ur1sf4XjB1/8ye/LsVCk9PF.UnnkUNcZ98Kf8I0wfQQBy', 'Rodrigo Iván',     'Paredes Núñez',   '+51 952100108', 'Ingeniería de Sistemas', 'SEED', 1),
  (1029, 'estudiante.antonella.ramirez', 'estudiante.antonella.ramirez@gestoracad.edu', '$2a$10$Z3CqD/m/Ur1sf4XjB1/8ye/LsVCk9PF.UnnkUNcZ98Kf8I0wfQQBy', 'Antonella Sofía',  'Ramírez Salas',   '+51 952100109', 'Ingeniería de Software', 'SEED', 1),
  (1030, 'estudiante.emilio.cabrera',    'estudiante.emilio.cabrera@gestoracad.edu',    '$2a$10$Z3CqD/m/Ur1sf4XjB1/8ye/LsVCk9PF.UnnkUNcZ98Kf8I0wfQQBy', 'Emilio Andrés',    'Cabrera Mendoza', '+51 952100110', 'Medicina Humana', 'SEED', 1);

INSERT IGNORE INTO tb_usuario_rol (usuario_id, rol_id, asignado_por)
SELECT id, 3, 'SEED' FROM tb_usuarios WHERE id BETWEEN 1021 AND 1030;

-- ---------------------------------------------------------------------------
-- 9. Fichas de alumnos
-- ---------------------------------------------------------------------------
INSERT IGNORE INTO tb_estudiantes
  (id, usuario_id, codigo, nombres, apellidos, documento_identidad, email, telefono,
   fecha_nacimiento, genero, direccion, carrera_id, facultad_id, ciclo_actual,
   creditos_aprobados, promedio_ponderado, condicion, estado_matricula, created_by, is_active)
VALUES
  (101, 1021, '2026-040011', 'Camila Alejandra', 'Flores Quispe', '46200001', 'estudiante.camila.flores@gestoracad.edu', '+51 952100101', '2005-03-14', 'FEMENINO', 'Av. Los Jardines 120, Lima', 4, 1, 2, 30, 15.80, 'REGULAR', 'MATRICULADO', 'SEED', 1),
  (102, 1022, '2026-040012', 'Sebastián Mateo', 'Rojas Huamán', '46200002', 'estudiante.sebastian.rojas@gestoracad.edu', '+51 952100102', '2006-07-22', 'MASCULINO', 'Calle Las Palmeras 340, Lima', 14, 1, 1, 0, 16.40, 'REGULAR', 'MATRICULADO', 'SEED', 1),
  (103, 1023, '2026-040013', 'Valeria Nicole', 'Salazar Paredes', '46200003', 'estudiante.valeria.salazar@gestoracad.edu', '+51 952100103', '2006-01-09', 'FEMENINO', 'Av. Seguridad 560, Lima', 15, 1, 1, 0, 17.10, 'REGULAR', 'MATRICULADO', 'SEED', 1),
  (104, 1024, '2026-040014', 'Diego Alonso', 'Mendoza Cárdenas', '46200004', 'estudiante.diego.mendoza@gestoracad.edu', '+51 952100104', '2005-11-30', 'MASCULINO', 'Jr. Los Ingenieros 780, Lima', 5, 1, 2, 28, 14.90, 'REGULAR', 'MATRICULADO', 'SEED', 1),
  (105, 1025, '2026-040015', 'Ariana Belén', 'Torres Ríos', '46200005', 'estudiante.ariana.torres@gestoracad.edu', '+51 952100105', '2004-05-18', 'FEMENINO', 'Av. Empresarial 230, Lima', 2, 3, 3, 52, 16.20, 'REGULAR', 'MATRICULADO', 'SEED', 1),
  (106, 1026, '2026-040016', 'Joaquín Esteban', 'Gutiérrez León', '46200006', 'estudiante.joaquin.gutierrez@gestoracad.edu', '+51 952100106', '2006-09-02', 'MASCULINO', 'Calle Justicia 450, Lima', 3, 4, 1, 0, 15.70, 'REGULAR', 'MATRICULADO', 'SEED', 1),
  (107, 1027, '2026-040017', 'Luciana Fernanda', 'Vega Castro', '46200007', 'estudiante.luciana.vega@gestoracad.edu', '+51 952100107', '2005-02-11', 'FEMENINO', 'Av. Salud 670, Lima', 1, 2, 2, 32, 17.50, 'REGULAR', 'MATRICULADO', 'SEED', 1),
  (108, 1028, '2026-040018', 'Rodrigo Iván', 'Paredes Núñez', '46200008', 'estudiante.rodrigo.paredes@gestoracad.edu', '+51 952100108', '2003-12-05', 'MASCULINO', 'Jr. Tecnología 890, Lima', 4, 1, 4, 68, 15.30, 'REGULAR', 'MATRICULADO', 'SEED', 1),
  (109, 1029, '2026-040019', 'Antonella Sofía', 'Ramírez Salas', '46200009', 'estudiante.antonella.ramirez@gestoracad.edu', '+51 952100109', '2005-08-27', 'FEMENINO', 'Av. Innovación 110, Lima', 14, 1, 2, 26, 16.80, 'REGULAR', 'MATRICULADO', 'SEED', 1),
  (110, 1030, '2026-040020', 'Emilio Andrés', 'Cabrera Mendoza', '46200010', 'estudiante.emilio.cabrera@gestoracad.edu', '+51 952100110', '2006-04-16', 'MASCULINO', 'Calle Bienestar 320, Lima', 1, 2, 1, 0, 15.10, 'REGULAR', 'MATRICULADO', 'SEED', 1);

COMMIT;
