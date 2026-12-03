-- ============================================================================
-- V34: amplía el resumen textual de horario de las secciones.
-- Con seis o más bloques el resumen superaba los 100 caracteres y provocaba
-- errores al guardar. La aplicación lo trunca a 255 caracteres.
-- ============================================================================

ALTER TABLE tb_secciones
    MODIFY COLUMN horario VARCHAR(255) NULL;
