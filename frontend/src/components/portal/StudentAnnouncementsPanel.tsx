import { useMemo, useState } from 'react';
import {
  AlertTriangle,
  BookOpen,
  Calendar,
  Check,
  CheckCheck,
  Megaphone,
  Search,
  UserRound,
} from 'lucide-react';
import { Badge } from '../ui/Badge';
import { Button } from '../ui/Button';
import { EmptyState } from '../ui/EmptyState';
import type { PortalAnnouncementDto } from '../../services/portalService';

interface StudentAnnouncementsPanelProps {
  announcements: PortalAnnouncementDto[];
  onMarkRead?: (announcementId: number) => void;
  onMarkAllRead?: () => void;
  markingId?: number | null;
  markingAll?: boolean;
}

type AnnouncementFilter = 'ALL' | 'UNREAD' | 'URGENTE' | 'AVISO' | 'INFO';

const TYPE_LABELS: Record<string, string> = {
  INFO: 'Informativo',
  AVISO: 'Aviso',
  URGENTE: 'Urgente',
};

const TYPE_VARIANTS = {
  INFO: 'info',
  AVISO: 'warning',
  URGENTE: 'danger',
} as const;

const formatPublishedAt = (value: string): string => {
  const date = new Date(value);
  return Number.isNaN(date.getTime())
    ? value
    : date.toLocaleString('es-PE', { dateStyle: 'medium', timeStyle: 'short' });
};

/** Bandeja interactiva de comunicados del estudiante con filtros, vista detalle y estado de lectura. */
export const StudentAnnouncementsPanel = ({
  announcements,
  onMarkRead,
  onMarkAllRead,
  markingId = null,
  markingAll = false,
}: StudentAnnouncementsPanelProps) => {
  const [query, setQuery] = useState('');
  const [filter, setFilter] = useState<AnnouncementFilter>('ALL');
  const [selectedId, setSelectedId] = useState<number | null>(null);

  const unreadCount = useMemo(
    () => announcements.filter((item) => !item.read).length,
    [announcements],
  );

  const filtered = useMemo(() => {
    const term = query.trim().toLocaleLowerCase();
    return announcements.filter((item) => {
      if (filter === 'UNREAD' && item.read) return false;
      if (filter !== 'ALL' && filter !== 'UNREAD' && item.type !== filter) return false;
      if (!term) return true;
      return `${item.title} ${item.message} ${item.courseCode} ${item.courseName} ${item.publishedBy ?? ''}`
        .toLocaleLowerCase()
        .includes(term);
    });
  }, [announcements, filter, query]);

  const activeAnnouncement = useMemo(
    () =>
      filtered.find((item) => item.id === selectedId)
      ?? filtered.find((item) => !item.read)
      ?? filtered[0]
      ?? null,
    [filtered, selectedId],
  );

  if (announcements.length === 0) {
    return (
      <EmptyState
        compact
        icon={<Megaphone size={22} />}
        title="Sin comunicados por ahora"
        description="Cuando tus docentes publiquen avisos para tus cursos, aparecerán aquí."
      />
    );
  }

  const filterChips: { key: AnnouncementFilter; label: string; count: number }[] = [
    { key: 'ALL', label: 'Todos', count: announcements.length },
    { key: 'UNREAD', label: 'Sin leer', count: unreadCount },
    { key: 'URGENTE', label: 'Urgentes', count: announcements.filter((a) => a.type === 'URGENTE').length },
    { key: 'AVISO', label: 'Avisos', count: announcements.filter((a) => a.type === 'AVISO').length },
    { key: 'INFO', label: 'Informativos', count: announcements.filter((a) => a.type === 'INFO').length },
  ];

  return (
    <div className="announcements-shell">
      <div className="announcements-toolbar">
        <div className="search-box announcements-toolbar__search">
          <Search size={15} color="var(--text-muted)" aria-hidden="true" />
          <input
            type="search"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            placeholder="Buscar comunicado, curso o docente..."
            aria-label="Buscar comunicados"
          />
        </div>

        <div className="announcements-filters" role="group" aria-label="Filtrar comunicados">
          {filterChips
            .filter((chip) => chip.key === 'ALL' || chip.key === 'UNREAD' || chip.count > 0)
            .map((chip) => (
              <button
                key={chip.key}
                type="button"
                className={`announcements-filter-pill${filter === chip.key ? ' is-active' : ''}`}
                aria-pressed={filter === chip.key}
                onClick={() => setFilter(chip.key)}
              >
                <span>{chip.label}</span>
                <span className="announcements-filter-pill__count">{chip.count}</span>
              </button>
            ))}
        </div>

        {unreadCount > 0 && onMarkAllRead && (
          <Button
            size="sm"
            variant="secondary"
            leftIcon={<CheckCheck size={14} />}
            isLoading={markingAll}
            onClick={onMarkAllRead}
          >
            Marcar todos como leídos
          </Button>
        )}
      </div>

      {filtered.length === 0 ? (
        <EmptyState
          compact
          icon={<Megaphone size={22} />}
          title="Sin comunicados para este filtro"
          description="Prueba cambiando la búsqueda o seleccionando otro estado."
          action={
            <Button
              size="sm"
              variant="secondary"
              onClick={() => {
                setQuery('');
                setFilter('ALL');
              }}
            >
              Mostrar todos
            </Button>
          }
        />
      ) : (
        <div className="announcements-workspace">
          <ul className="announcement-list">
            {filtered.map((announcement) => {
              const isSelected = activeAnnouncement?.id === announcement.id;
              const TypeIcon = announcement.type === 'URGENTE' ? AlertTriangle : Megaphone;
              return (
                <li
                  key={announcement.id}
                  className={`announcement-card is-${announcement.type.toLowerCase()}${
                    announcement.read ? ' is-read' : ' is-unread'
                  }${isSelected ? ' is-selected' : ''}`}
                  onClick={() => setSelectedId(announcement.id)}
                >
                  <div className="announcement-card__head">
                    <span className="announcement-card__icon" aria-hidden="true">
                      <TypeIcon size={15} />
                    </span>
                    <Badge
                      variant={TYPE_VARIANTS[announcement.type as keyof typeof TYPE_VARIANTS] ?? 'outline'}
                      size="sm"
                    >
                      {TYPE_LABELS[announcement.type] ?? announcement.type}
                    </Badge>
                    <span className="announcement-card__course">
                      {announcement.courseCode}-{announcement.sectionCode} · {announcement.courseName}
                    </span>
                    {!announcement.read && (
                      <span className="announcement-card__unread-dot" title="Sin leer" aria-label="Sin leer" />
                    )}
                    <span className="announcement-card__date">{formatPublishedAt(announcement.publishedAt)}</span>
                  </div>
                  <strong className="announcement-card__title">
                    <button
                      type="button"
                      className="announcement-card__title-btn"
                      onClick={(event) => {
                        event.stopPropagation();
                        setSelectedId(announcement.id);
                      }}
                    >
                      {announcement.title}
                    </button>
                  </strong>
                  <p className="announcement-card__message">{announcement.message}</p>
                  <div className="announcement-card__foot">
                    <span className="announcement-card__author">
                      {announcement.publishedBy ? `Publicado por ${announcement.publishedBy}` : 'Comunicado del curso'}
                    </span>
                    {announcement.read ? (
                      <span className="announcement-card__read">
                        <Check size={13} aria-hidden="true" /> Leído
                      </span>
                    ) : (
                      <Button
                        size="sm"
                        variant="ghost"
                        onClick={(event) => {
                          event.stopPropagation();
                          onMarkRead?.(announcement.id);
                        }}
                        isLoading={markingId === announcement.id}
                        disabled={!onMarkRead}
                      >
                        Marcar como leído
                      </Button>
                    )}
                  </div>
                </li>
              );
            })}
          </ul>

          {activeAnnouncement && (
            <aside className={`announcement-reader is-${activeAnnouncement.type.toLowerCase()}`} aria-label="Detalle del comunicado">
              <div className="announcement-reader__head">
                <div className="announcement-reader__badges">
                  <Badge
                    variant={TYPE_VARIANTS[activeAnnouncement.type as keyof typeof TYPE_VARIANTS] ?? 'outline'}
                    size="sm"
                  >
                    {TYPE_LABELS[activeAnnouncement.type] ?? activeAnnouncement.type}
                  </Badge>
                  {!activeAnnouncement.read && (
                    <Badge variant="warning" size="sm">Sin leer</Badge>
                  )}
                </div>
                <span className="announcement-reader__date">
                  <Calendar size={12} aria-hidden="true" />
                  {formatPublishedAt(activeAnnouncement.publishedAt)}
                </span>
              </div>

              <h4 className="announcement-reader__title">{activeAnnouncement.title}</h4>

              <div className="announcement-reader__meta">
                <span>
                  <BookOpen size={13} aria-hidden="true" />
                  {activeAnnouncement.courseCode}-{activeAnnouncement.sectionCode} · {activeAnnouncement.courseName}
                </span>
                <span>
                  <UserRound size={13} aria-hidden="true" />
                  {activeAnnouncement.publishedBy ? `Publicado por ${activeAnnouncement.publishedBy}` : 'Docente del curso'}
                </span>
              </div>

              <div className="announcement-reader__body">
                <p>{activeAnnouncement.message}</p>
              </div>

              <div className="announcement-reader__foot">
                {activeAnnouncement.read ? (
                  <span className="announcement-reader__done">
                    <Check size={14} aria-hidden="true" /> Comunicado marcado como leído
                  </span>
                ) : (
                  <Button
                    size="sm"
                    variant="primary"
                    leftIcon={<Check size={14} />}
                    onClick={() => {
                      setSelectedId(activeAnnouncement.id);
                      onMarkRead?.(activeAnnouncement.id);
                    }}
                    isLoading={markingId === activeAnnouncement.id}
                    disabled={!onMarkRead}
                  >
                    Marcar como leído
                  </Button>
                )}
              </div>
            </aside>
          )}
        </div>
      )}
    </div>
  );
};
