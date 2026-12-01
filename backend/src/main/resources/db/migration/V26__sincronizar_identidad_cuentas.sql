-- Alinea el nombre legal de las cuentas con la ficha institucional vinculada.
-- La ficha (estudiante/docente activa) es la fuente de verdad del nombre.
-- Es idempotente: solo actualiza cuando el valor difiere y no está en blanco.
UPDATE tb_usuarios u
JOIN tb_estudiantes e ON e.usuario_id = u.id AND e.is_active = 1
SET u.nombre = e.nombres,
    u.apellido = e.apellidos
WHERE TRIM(e.nombres) <> ''
  AND TRIM(e.apellidos) <> ''
  AND (u.nombre <> e.nombres OR u.apellido <> e.apellidos);

UPDATE tb_usuarios u
JOIN tb_docentes d ON d.usuario_id = u.id AND d.is_active = 1
SET u.nombre = d.nombres,
    u.apellido = d.apellidos
WHERE TRIM(d.nombres) <> ''
  AND TRIM(d.apellidos) <> ''
  AND (u.nombre <> d.nombres OR u.apellido <> d.apellidos);
