import { describe, expect, it } from 'vitest';
import { renderToStaticMarkup } from 'react-dom/server';
import { StudentPaymentsPanel } from './StudentPaymentsPanel';

describe('StudentPaymentsPanel', () => {
  it('muestra totales, pagos y vencimientos', () => {
    const html = renderToStaticMarkup(
      <StudentPaymentsPanel
        loading={false}
        account={{
          totalPaid: 1350,
          totalPending: 900,
          overdueCount: 1,
          nextDueDate: '2026-11-15',
          nextConcept: 'Pensión noviembre 2026',
          payments: [
            {
              id: 1,
              concept: 'Matrícula 2026-II',
              amount: 450,
              dueDate: '2026-08-05',
              status: 'PAGADO',
              paidAt: '2026-08-02T10:30:00',
              method: 'Transferencia',
              reference: 'TRX-001',
              overdue: false,
            },
            {
              id: 2,
              concept: 'Pensión noviembre 2026',
              amount: 450,
              dueDate: '2026-11-15',
              status: 'PENDIENTE',
              overdue: true,
            },
          ],
        }}
      />
    );

    expect(html).toContain('Total pendiente');
    expect(html).toContain('Matrícula 2026-II');
    expect(html).toContain('Pensión noviembre 2026');
    expect(html).toContain('Vencido');
    expect(html).toContain('Regulariza este pago');
  });

  it('muestra un estado vacío sin movimientos', () => {
    const html = renderToStaticMarkup(
      <StudentPaymentsPanel loading={false} account={{ totalPaid: 0, totalPending: 0, overdueCount: 0, payments: [] }} />
    );
    expect(html).toContain('Sin movimientos registrados');
  });
});
