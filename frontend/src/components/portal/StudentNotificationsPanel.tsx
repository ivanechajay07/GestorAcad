import { useState } from 'react';
import { Bell, CheckCheck, ChevronDown, ChevronUp, ClipboardList, FileCheck2, FileText, Inbox, Megaphone, MessageSquare } from 'lucide-react';
import type { LucideIcon } from 'lucide-react';
import { Link } from 'react-router-dom';
import { Badge } from '../ui/Badge';
import { Button } from '../ui/Button';
import { EmptyState } from '../ui/EmptyState';
import { Pagination } from '../ui/Pagination';
import type { StudentNotificationDto } from '../../services/studentNotificationService';

interface StudentNotificationsPanelProps {
  notifications: StudentNotificationDto[];
  loading: boolean;
  markingId: number | null;
  onMarkRead: (notificationId: number) => void;
  onMarkAll: () => void;
  /** Muestra solo las primeras N notificaciones con opción de expandir. */
  previewLimit?: number;
  /** Cantidad de notificaciones por página (por defecto 8). */
  pageSize?: number;
}

const NOTIFICATION_LABELS: Record<string, string> = {
  COMUNICADO: 'Comunicado',
  MATERIAL: 'Material',
  TAREA: 'Tarea',
  ENTREGA: 'Entrega',
  JUSTIFICACION: 'Justificación',
  SOLICITUD: 'Solicitud',
  NOTA: 'Nota',
  MENSAJE: 'Mensaje',
};

const NOTIFICATION_ICONS: Record<string, LucideIcon> = {
  COMUNICADO: Megaphone,
  MATERIAL: FileText,
  TAREA: ClipboardList,
  ENTREGA: ClipboardList,
  JUSTIFICACION: FileCheck2,
  SOLICITUD: Inbox,
  NOTA: ClipboardList,
  MENSAJE: MessageSquare,
};

const NOTIFICATION_VARIANTS = {
  COMUNICADO: 'info',
  MATERIAL: 'outline',
  TAREA: 'warning',
  ENTREGA: 'success',
  JUSTIFICACION: 'info',
  SOLICITUD: 'success',
  NOTA: 'success',
  MENSAJE: 'info',
} as const;

const formatDateTime = (value?: string | null): string => {
  if (!value) return '—';
  const date = new Date(value);
  return Number.isNaN(date.getTime())
    ? value
    : date.toLocaleString('es-PE', { dateStyle: 'medium', timeStyle: 'short' });
};

/** Convierte enlaces antiguos basados en anclas a las vistas actuales del portal. */
const resolveNotificationLink = (notification: StudentNotificationDto): string | null => {
  const link = notification.link;
  if (!link) return null;
  if (link === '/my-progress#student-priorities') {
    if (notification.type === 'COMUNICADO') return '/my-progress?view=bandeja&tab=comunicados';
    if (notification.type === 'MENSAJE') return '/my-progress?view=bandeja&tab=mensajes';
    if (notification.type === 'MATERIAL' || notification.type === 'TAREA') return '/my-progress?view=trabajo';
    if (notification.type === 'JUSTIFICACION') return '/my-progress?view=cursos';
    if (notification.type === 'SOLICITUD') return '/my-progress?view=servicios';
    return '/my-progress?view=resumen';
  }
  if (link === '/my-progress#student-services') return '/my-progress?view=servicios';
  return link;
};

/** Bandeja persistente de notificaciones del estudiante. */
export const StudentNotificationsPanel = ({
  notifications,
  loading,
  markingId,
  onMarkRead,
  onMarkAll,
  previewLimit,
  pageSize = 8,
}: StudentNotificationsPanelProps) => {
  const [expanded, setExpanded] = useState(false);
  const [page, setPage] = useState(1);
  const [currentPageSize, setCurrentPageSize] = useState(pageSize);
  const unread = notifications.filter((notification) => !notification.read).length;
  const canCollapse = previewLimit != null && notifications.length > previewLimit;
  const totalPages = Math.max(1, Math.ceil(notifications.length / currentPageSize));
  const safePage = Math.min(page, totalPages);
  const pagedNotifications = notifications.slice(
    (safePage - 1) * currentPageSize,
    safePage * currentPageSize,
  );
  const visibleNotifications = canCollapse
    ? (expanded ? notifications : notifications.slice(0, previewLimit))
    : pagedNotifications;

  if (loading) {
    return <p className="student-services__empty">Cargando notificaciones...</p>;
  }

  if (notifications.length === 0) {
    return (
      <EmptyState
        compact
        icon={<Bell size={22} />}
        title="Sin notificaciones"
        description="Cuando haya novedades en tus cursos o trámites, aparecerán aquí."
      />
    );
  }

  return (
    <div className="student-notifications notification-panel">
      {unread > 0 && (
        <div className="student-notifications__toolbar">
          <span>{unread} sin leer</span>
          <Button size="sm" variant="secondary" leftIcon={<CheckCheck size={14} />} onClick={onMarkAll}>
            Marcar todas como leídas
          </Button>
        </div>
      )}

      <ul className="notification-list">
        {visibleNotifications.map((notification) => {
          const target = resolveNotificationLink(notification);
          const NotificationIcon = NOTIFICATION_ICONS[notification.type] ?? Bell;
          return (
          <li
            className={`notification-card${notification.read ? ' is-read' : ''}`}
            key={notification.id}
          >
            <span className="notification-card__icon" aria-hidden="true">
              <NotificationIcon size={16} />
            </span>
            <div className="notification-card__body">
              <div className="notification-card__line">
                <Badge
                  variant={NOTIFICATION_VARIANTS[notification.type as keyof typeof NOTIFICATION_VARIANTS] ?? 'outline'}
                  size="sm"
                >
                  {NOTIFICATION_LABELS[notification.type] ?? notification.type}
                </Badge>
                <strong className="notification-card__title">{notification.title}</strong>
                <span className="notification-card__date">{formatDateTime(notification.createdAt)}</span>
              </div>
              <p className="notification-card__message">{notification.message}</p>
            </div>
            <div className="notification-card__actions">
              {target && (
                target.startsWith('/') ? (
                  <Link
                    className="btn"
                    data-variant="ghost"
                    data-size="sm"
                    to={target}
                    onClick={() => {
                      if (!notification.read) {
                        onMarkRead(notification.id);
                      }
                    }}
                  >
                    Ver detalle
                  </Link>
                ) : (
                  <a
                    className="btn"
                    data-variant="ghost"
                    data-size="sm"
                    href={target}
                    target="_blank"
                    rel="noreferrer noopener"
                  >
                    Ver detalle
                  </a>
                )
              )}
              {!notification.read && (
                <Button
                  size="sm"
                  variant="ghost"
                  onClick={() => onMarkRead(notification.id)}
                  isLoading={markingId === notification.id}
                >
                  Marcar como leída
                </Button>
              )}
            </div>
          </li>
          );
        })}
      </ul>

      {canCollapse && (
        <div className="notification-panel__more">
          <Button
            size="sm"
            variant="ghost"
            rightIcon={expanded ? <ChevronUp size={14} /> : <ChevronDown size={14} />}
            onClick={() => setExpanded((value) => !value)}
          >
            {expanded
              ? 'Mostrar menos'
              : `Ver todas las notificaciones (${notifications.length})`}
          </Button>
        </div>
      )}

      {!canCollapse && notifications.length > currentPageSize && (
        <Pagination
          page={safePage}
          pageSize={currentPageSize}
          total={notifications.length}
          itemLabel="notificaciones"
          onChange={setPage}
          onPageSizeChange={(nextSize) => {
            setCurrentPageSize(nextSize);
            setPage(1);
          }}
        />
      )}
    </div>
  );
};
