import { AlertTriangle, CheckCircle2, CreditCard, Receipt } from 'lucide-react';
import { Badge } from '../ui/Badge';
import { EmptyState } from '../ui/EmptyState';
import type { StudentAccountDto } from '../../services/portalService';

interface StudentPaymentsPanelProps {
  account: StudentAccountDto | null;
  loading: boolean;
}

const money = (value: number): string =>
  new Intl.NumberFormat('es-PE', { style: 'currency', currency: 'PEN' }).format(value);

const formatDate = (value?: string | null): string => {
  if (!value) return '—';
  const date = new Date(`${value}T00:00:00`);
  return Number.isNaN(date.getTime())
    ? value
    : date.toLocaleDateString('es-PE', { day: '2-digit', month: 'short', year: 'numeric' });
};

/** Estado de cuenta y obligaciones del estudiante. */
export const StudentPaymentsPanel = ({ account, loading }: StudentPaymentsPanelProps) => {
  if (loading) {
    return <p className="student-services__empty">Cargando estado de cuenta...</p>;
  }

  if (!account || account.payments.length === 0) {
    return (
      <EmptyState
        compact
        icon={<Receipt size={22} />}
        title="Sin movimientos registrados"
        description="Cuando la administración registre obligaciones o pagos, aparecerán aquí."
      />
    );
  }

  return (
    <div className="student-payments">
      <div className="student-payments__summary">
        <div className="student-payments__stat">
          <span>Total pendiente</span>
          <strong className={account.totalPending > 0 ? 'is-warning' : 'is-success'}>
            {money(account.totalPending)}
          </strong>
          <small>{account.payments.filter((payment) => payment.status === 'PENDIENTE').length} obligaciones</small>
        </div>
        <div className="student-payments__stat">
          <span>Pagado</span>
          <strong>{money(account.totalPaid)}</strong>
          <small>Pagos registrados</small>
        </div>
        <div className="student-payments__stat">
          <span>Vencidas</span>
          <strong className={account.overdueCount > 0 ? 'is-warning' : 'is-success'}>
            {account.overdueCount}
          </strong>
          <small>{account.overdueCount > 0 ? 'Requieren atención' : 'Sin vencimientos'}</small>
        </div>
        <div className="student-payments__stat">
          <span>Próximo vencimiento</span>
          <strong>{formatDate(account.nextDueDate)}</strong>
          <small>{account.nextConcept ?? 'Sin pendientes'}</small>
        </div>
      </div>

      <ul className="payment-list">
        {account.payments.map((payment) => (
          <li className={`payment-card${payment.overdue ? ' is-overdue' : ''}`} key={payment.id}>
            <div className="payment-card__main">
              <span className="payment-card__icon">
                {payment.status === 'PAGADO'
                  ? <CheckCircle2 size={17} aria-hidden="true" />
                  : <CreditCard size={17} aria-hidden="true" />}
              </span>
              <div>
                <strong>{payment.concept}</strong>
                <span className="payment-card__meta">
                  Vence: {formatDate(payment.dueDate)}
                  {payment.periodCode ? ` · ${payment.periodCode}` : ''}
                </span>
              </div>
            </div>
            <div className="payment-card__aside">
              <strong>{money(payment.amount)}</strong>
              <Badge variant={payment.status === 'PAGADO' ? 'success' : payment.overdue ? 'danger' : 'warning'} size="sm">
                {payment.status === 'PAGADO' ? 'Pagado' : payment.overdue ? 'Vencido' : 'Pendiente'}
              </Badge>
            </div>
            {payment.status === 'PAGADO' && (
              <span className="payment-card__detail">
                {payment.paidAt ? new Date(payment.paidAt).toLocaleString('es-PE', { dateStyle: 'medium', timeStyle: 'short' }) : ''}
                {payment.method ? ` · ${payment.method}` : ''}
                {payment.reference ? ` · ${payment.reference}` : ''}
              </span>
            )}
            {payment.overdue && (
              <span className="payment-card__alert">
                <AlertTriangle size={13} aria-hidden="true" /> Regulariza este pago con la administración.
              </span>
            )}
          </li>
        ))}
      </ul>
    </div>
  );
};
