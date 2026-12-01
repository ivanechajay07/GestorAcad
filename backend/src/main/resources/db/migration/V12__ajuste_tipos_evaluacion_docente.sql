-- Ajuste de tipos para coincidir con el mapeo JPA de la evaluación docente.
ALTER TABLE tb_evaluaciones_docentes
    MODIFY claridad INT NOT NULL,
    MODIFY dominio INT NOT NULL,
    MODIFY metodologia INT NOT NULL,
    MODIFY trato INT NOT NULL,
    MODIFY puntualidad INT NOT NULL;
