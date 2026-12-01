import { useMemo, useState } from 'react';
import { CalendarDays, ChevronLeft, ChevronRight, Clock3 } from 'lucide-react';
import { Badge } from '../ui/Badge';
import { Button } from '../ui/Button';
import type { CalendarEventType, StudentCalendarEvent } from '../../utils/studentCalendar';

interface StudentCalendarPanelProps {
  events: StudentCalendarEvent[];
}

const WEEKDAYS = ['lu', 'ma', 'mi', 'ju', 'vi', 'sá', 'do'];

const EVENT_LABELS: Record<string, string> = {
  EVALUACION: 'Evaluación',
  TAREA: 'Tarea',
  PERIODO: 'Periodo',
  MATRICULA: 'Matrícula',
};

const EVENT_VARIANTS = {
  EVALUACION: 'info',
  TAREA: 'warning',
  PERIODO: 'outline',
  MATRICULA: 'success',
} as const;

const toISO = (date: Date): string =>
  `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;

const parseISO = (value: string): Date => {
  const [year, month, day] = value.split('-').map(Number);
  return new Date(year, month - 1, day);
};

const formatLong = (date: Date): string =>
  date.toLocaleDateString('es-PE', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });

const formatShort = (value: string): string =>
  parseISO(value).toLocaleDateString('es-PE', { day: '2-digit', month: 'short' });

const capitalize = (value: string): string =>
  value ? value.charAt(0).toUpperCase() + value.slice(1) : value;

/** Calendario mensual interactivo con evaluaciones, tareas y fechas del periodo. */
export const StudentCalendarPanel = ({ events }: StudentCalendarPanelProps) => {
  const today = useMemo(() => new Date(), []);
  const todayISO = toISO(today);
  const [selectedDate, setSelectedDate] = useState(todayISO);
  const [visibleMonth, setVisibleMonth] = useState(
    () => new Date(today.getFullYear(), today.getMonth(), 1)
  );
  const [typeFilter, setTypeFilter] = useState<'ALL' | CalendarEventType>('ALL');

  const filteredEvents = useMemo(
    () => (typeFilter === 'ALL' ? events : events.filter((event) => event.type === typeFilter)),
    [events, typeFilter]
  );

  const eventsByDate = useMemo(() => {
    const map = new Map<string, StudentCalendarEvent[]>();
    filteredEvents.forEach((event) => {
      map.set(event.date, [...(map.get(event.date) ?? []), event]);
    });
    return map;
  }, [filteredEvents]);

  const cells = useMemo(() => {
    const year = visibleMonth.getFullYear();
    const month = visibleMonth.getMonth();
    const first = new Date(year, month, 1);
    const offset = (first.getDay() + 6) % 7;
    return Array.from({ length: 42 }, (_, index) => {
      const date = new Date(year, month, index - offset + 1);
      return {
        date,
        iso: toISO(date),
        outside: date.getMonth() !== month,
      };
    });
  }, [visibleMonth]);

  const selectedEvents = eventsByDate.get(selectedDate) ?? [];
  const upcoming = useMemo(
    () => filteredEvents.filter((event) => event.date >= selectedDate).slice(0, 5),
    [filteredEvents, selectedDate]
  );

  const moveMonth = (delta: number) => {
    setVisibleMonth((current) => new Date(current.getFullYear(), current.getMonth() + delta, 1));
  };

  const goToday = () => {
    setSelectedDate(todayISO);
    setVisibleMonth(new Date(today.getFullYear(), today.getMonth(), 1));
  };

  return (
    <div className="student-calendar">
      <div className="student-calendar__toolbar">
        <div className="student-calendar__filters" role="group" aria-label="Filtrar calendario por tipo de evento">
          {(['ALL', 'EVALUACION', 'TAREA', 'PERIODO', 'MATRICULA'] as const).map((type) => (
            <button
              key={type}
              type="button"
              className={`student-calendar__filter${typeFilter === type ? ' is-active' : ''}`}
              aria-pressed={typeFilter === type}
              onClick={() => setTypeFilter(type)}
            >
              {type === 'ALL' ? 'Todos' : EVENT_LABELS[type]}
            </button>
          ))}
        </div>
        <span className="student-calendar__filter-count">
          {filteredEvents.length} {filteredEvents.length === 1 ? 'evento' : 'eventos'}
        </span>
      </div>

      <div className="student-calendar__layout">
        <div className="student-calendar__main">
          <div className="student-calendar__head">
            <div>
              <strong className="student-calendar__title">
                {capitalize(visibleMonth.toLocaleDateString('es-PE', { month: 'long', year: 'numeric' }))}
              </strong>
              <span className="student-calendar__subtitle">
                {filteredEvents.length} {filteredEvents.length === 1 ? 'evento académico' : 'eventos académicos'}
              </span>
            </div>
            <div className="student-calendar__nav">
              <Button size="sm" variant="ghost" onClick={() => moveMonth(-1)} aria-label="Mes anterior">
                <ChevronLeft size={16} />
              </Button>
              <Button size="sm" variant="secondary" onClick={goToday}>Hoy</Button>
              <Button size="sm" variant="ghost" onClick={() => moveMonth(1)} aria-label="Mes siguiente">
                <ChevronRight size={16} />
              </Button>
            </div>
          </div>

          <div className="student-calendar__weekdays" aria-hidden="true">
            {WEEKDAYS.map((day) => <span key={day}>{day}</span>)}
          </div>

          <div className="student-calendar__grid" role="group" aria-label="Calendario académico mensual">
            {cells.map((cell) => {
              const dayEvents = eventsByDate.get(cell.iso) ?? [];
              const isSelected = cell.iso === selectedDate;
              const isToday = cell.iso === todayISO;
              return (
                <button
                  type="button"
                  key={cell.iso}
                  aria-pressed={isSelected}
                  aria-current={isToday ? 'date' : undefined}
                  aria-label={`${formatLong(cell.date)}${dayEvents.length > 0 ? `, ${dayEvents.length} eventos` : ', sin eventos'}`}
                  className={[
                    'student-calendar__day',
                    cell.outside ? 'is-outside' : '',
                    isSelected ? 'is-selected' : '',
                    isToday ? 'is-today' : '',
                    dayEvents.length > 0 ? 'has-events' : '',
                  ].filter(Boolean).join(' ')}
                  onClick={() => setSelectedDate(cell.iso)}
                >
                  <span className="student-calendar__number">{cell.date.getDate()}</span>
                  {dayEvents.length > 0 && (
                    <span className="student-calendar__dots" aria-hidden="true">
                      {dayEvents.slice(0, 3).map((event) => (
                        <span key={event.id} className={`is-${event.type.toLowerCase()}`} />
                      ))}
                    </span>
                  )}
                </button>
              );
            })}
          </div>

          <div className="student-calendar__legend" aria-label="Leyenda del calendario">
            {Object.entries(EVENT_LABELS).map(([type, label]) => (
              <span key={type} className={`student-calendar__legend-item is-${type.toLowerCase()}`}>
                <span aria-hidden="true" /> {label}
              </span>
            ))}
          </div>
        </div>

        <aside className="student-calendar__side">
          <div className="student-calendar__events">
            <div className="student-calendar__events-head">
              <strong>
                <CalendarDays size={15} aria-hidden="true" />
                {capitalize(formatLong(parseISO(selectedDate)))}
              </strong>
              <Badge variant="outline" size="sm">
                {selectedEvents.length} {selectedEvents.length === 1 ? 'evento' : 'eventos'}
              </Badge>
            </div>

            {selectedEvents.length === 0 ? (
              <p className="student-calendar__empty">
                <Clock3 size={15} aria-hidden="true" /> No hay eventos para este día.
              </p>
            ) : (
              <ul className="student-calendar__event-list">
                {selectedEvents.map((event) => (
                  <li className={`student-calendar__event is-${event.type.toLowerCase()}`} key={event.id}>
                    <span className="student-calendar__event-date">{formatShort(event.date)}</span>
                    <div>
                      <strong>{event.title}</strong>
                      <span>{event.detail}</span>
                    </div>
                    <Badge
                      variant={EVENT_VARIANTS[event.type as keyof typeof EVENT_VARIANTS] ?? 'outline'}
                      size="sm"
                    >
                      {EVENT_LABELS[event.type] ?? event.type}
                    </Badge>
                  </li>
                ))}
              </ul>
            )}
          </div>

          {upcoming.length > 0 && (
            <div className="student-calendar__upcoming">
              <span className="student-calendar__upcoming-title">Próximos eventos</span>
              <ul>
                {upcoming.map((event) => (
                  <li key={event.id}>
                    <span>{formatShort(event.date)}</span>
                    <strong>{event.title}</strong>
                    <span>{EVENT_LABELS[event.type] ?? event.type}</span>
                  </li>
                ))}
              </ul>
            </div>
          )}
        </aside>
      </div>
    </div>
  );
};
