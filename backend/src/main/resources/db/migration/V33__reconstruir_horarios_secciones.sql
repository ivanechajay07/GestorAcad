-- ============================================================================
-- V33: reconstruye el resumen textual de horario de las secciones.
--
-- `ServicioHorarioSeccion` mantiene `tb_secciones.horario` al agregar o retirar
-- bloques, pero las ediciones de sección podían sobrescribirlo con vacío.
-- Esta migración repara las secciones que ya tienen bloques activos.
-- ============================================================================

UPDATE tb_secciones s
JOIN (
    SELECT h.seccion_id,
           GROUP_CONCAT(
               CONCAT(
                   CASE h.dia_semana
                       WHEN 'LUNES' THEN 'LUN'
                       WHEN 'MARTES' THEN 'MAR'
                       WHEN 'MIERCOLES' THEN 'MIÉ'
                       WHEN 'JUEVES' THEN 'JUE'
                       WHEN 'VIERNES' THEN 'VIE'
                       WHEN 'SABADO' THEN 'SÁB'
                       WHEN 'DOMINGO' THEN 'DOM'
                       ELSE h.dia_semana
                   END,
                   ' ',
                   DATE_FORMAT(h.hora_inicio, '%H:%i'),
                   '-',
                   DATE_FORMAT(h.hora_fin, '%H:%i')
               )
               ORDER BY FIELD(h.dia_semana, 'LUNES', 'MARTES', 'MIERCOLES', 'JUEVES', 'VIERNES', 'SABADO', 'DOMINGO')
               SEPARATOR ' · '
           ) AS resumen
      FROM tb_seccion_horarios h
     WHERE h.is_active = 1
     GROUP BY h.seccion_id
) horarios ON horarios.seccion_id = s.id
SET s.horario = horarios.resumen;
