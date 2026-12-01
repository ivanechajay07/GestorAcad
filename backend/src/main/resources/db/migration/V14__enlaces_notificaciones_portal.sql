-- Adapta los enlaces históricos de notificaciones a las vistas del portal.
UPDATE tb_notificaciones
SET enlace = CASE
        WHEN tipo IN ('MATERIAL', 'TAREA') THEN '/my-progress?view=trabajo'
        WHEN tipo = 'COMUNICADO' THEN '/my-progress?view=bandeja'
        WHEN tipo = 'JUSTIFICACION' THEN '/my-progress?view=cursos'
        WHEN tipo = 'SOLICITUD' THEN '/my-progress?view=servicios'
        ELSE '/my-progress?view=bandeja'
    END
WHERE enlace = '/my-progress#student-priorities';

UPDATE tb_notificaciones
SET enlace = '/my-progress?view=servicios'
WHERE enlace = '/my-progress#student-services';
