-- ============================================================================
-- Contraseñas solicitadas:
--   Docentes  -> Docente123$
--   Alumnos   -> Alumno123$
-- Se actualizan todas las cuentas vinculadas a fichas de docente/estudiante y
-- se incrementa token_version para invalidar sesiones abiertas.
-- ============================================================================
SET NAMES utf8mb4;

UPDATE tb_usuarios u
JOIN tb_docentes d ON d.usuario_id = u.id
SET u.password_hash = '$2b$10$tTsJnyuw7.wt4b6dB06GB.qHmWrM42vGL2znXvSbr4iMXnwbdYDv6',
    u.token_version = u.token_version + 1,
    u.updated_by = 'SEED';

UPDATE tb_usuarios u
JOIN tb_estudiantes e ON e.usuario_id = u.id
SET u.password_hash = '$2b$10$J0LLP3OkjE4X3jdwJv6jbuohGZu0wslmkcpG22ss9VEchLyIdF0DG',
    u.token_version = u.token_version + 1,
    u.updated_by = 'SEED';
