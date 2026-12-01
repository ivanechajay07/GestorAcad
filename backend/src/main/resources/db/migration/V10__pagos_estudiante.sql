-- Estado de cuenta y pagos del estudiante.
CREATE TABLE tb_pagos_estudiante (
    id BIGINT NOT NULL AUTO_INCREMENT,
    estudiante_id BIGINT NOT NULL,
    periodo_id BIGINT NULL,
    concepto VARCHAR(150) NOT NULL,
    monto DECIMAL(10,2) NOT NULL,
    fecha_vencimiento DATE NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'PENDIENTE',
    fecha_pago TIMESTAMP NULL DEFAULT NULL,
    metodo VARCHAR(50) NULL,
    referencia VARCHAR(100) NULL,
    is_active TINYINT(1) NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP,
    created_by VARCHAR(100) NOT NULL DEFAULT 'SISTEMA',
    updated_by VARCHAR(100) NULL,
    deleted_at TIMESTAMP NULL DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_pagos_estudiante (estudiante_id, estado, is_active),
    KEY idx_pagos_vencimiento (fecha_vencimiento, estado),
    CONSTRAINT fk_pagos_estudiante FOREIGN KEY (estudiante_id) REFERENCES tb_estudiantes (id) ON DELETE CASCADE,
    CONSTRAINT fk_pagos_periodo FOREIGN KEY (periodo_id) REFERENCES tb_periodos_academicos (id) ON DELETE SET NULL,
    CONSTRAINT chk_pago_monto CHECK (monto >= 0),
    CONSTRAINT chk_pago_estado CHECK (estado IN ('PENDIENTE', 'PAGADO'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='Pagos y obligaciones del estudiante';

INSERT INTO tb_pagos_estudiante (estudiante_id, periodo_id, concepto, monto, fecha_vencimiento, estado, fecha_pago, metodo, referencia, created_by)
SELECT e.id, p.id, 'Matrícula 2026-II', 450.00, '2026-08-05', 'PAGADO', '2026-08-02 10:30:00', 'Transferencia', 'TRX-2026-0802-001', 'SISTEMA'
FROM tb_estudiantes e
JOIN tb_periodos_academicos p ON p.codigo = '2026-II'
WHERE e.codigo = '2023-010482';

INSERT INTO tb_pagos_estudiante (estudiante_id, periodo_id, concepto, monto, fecha_vencimiento, estado, fecha_pago, metodo, referencia, created_by)
SELECT e.id, p.id, 'Pensión setiembre 2026', 450.00, '2026-09-15', 'PAGADO', '2026-09-12 09:15:00', 'Transferencia', 'TRX-2026-0912-014', 'SISTEMA'
FROM tb_estudiantes e
JOIN tb_periodos_academicos p ON p.codigo = '2026-II'
WHERE e.codigo = '2023-010482';

INSERT INTO tb_pagos_estudiante (estudiante_id, periodo_id, concepto, monto, fecha_vencimiento, estado, fecha_pago, metodo, referencia, created_by)
SELECT e.id, p.id, 'Pensión octubre 2026', 450.00, '2026-10-15', 'PAGADO', '2026-10-10 16:40:00', 'Transferencia', 'TRX-2026-1010-022', 'SISTEMA'
FROM tb_estudiantes e
JOIN tb_periodos_academicos p ON p.codigo = '2026-II'
WHERE e.codigo = '2023-010482';

INSERT INTO tb_pagos_estudiante (estudiante_id, periodo_id, concepto, monto, fecha_vencimiento, estado, created_by)
SELECT e.id, p.id, 'Pensión noviembre 2026', 450.00, '2026-11-15', 'PENDIENTE', 'SISTEMA'
FROM tb_estudiantes e
JOIN tb_periodos_academicos p ON p.codigo = '2026-II'
WHERE e.codigo = '2023-010482';

INSERT INTO tb_pagos_estudiante (estudiante_id, periodo_id, concepto, monto, fecha_vencimiento, estado, created_by)
SELECT e.id, p.id, 'Pensión diciembre 2026', 450.00, '2026-12-15', 'PENDIENTE', 'SISTEMA'
FROM tb_estudiantes e
JOIN tb_periodos_academicos p ON p.codigo = '2026-II'
WHERE e.codigo = '2023-010482';
