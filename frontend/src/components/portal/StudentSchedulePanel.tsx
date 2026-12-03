import type { CSSProperties } from 'react';
import type { PortalScheduleBlockDto } from '../../services/portalService';

export interface StudentScheduleEntry extends PortalScheduleBlockDto {
  courseCode: string;
  courseName: string;
  sectionCode?: string;
}

interface StudentSchedulePanelProps {
  entries: StudentScheduleEntry[];
}

const DAYS = [
  { key: 'LUNES', label: 'Lunes' },
  { key: 'MARTES', label: 'Martes' },
  { key: 'MIERCOLES', label: 'Miércoles' },
  { key: 'JUEVES', label: 'Jueves' },
  { key: 'VIERNES', label: 'Viernes' },
  { key: 'SABADO', label: 'Sábado' },
];

const normalizeDay = (value: string): string =>
  value
    .toLocaleUpperCase()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .trim();

const COURSE_ACCENTS = ['#2563eb', '#0891b2', '#7c3aed', '#059669', '#d97706', '#e11d48'];

const accentFor = (code: string): string => {
  let hash = 0;
  for (let index = 0; index < code.length; index += 1) {
    hash = code.charCodeAt(index) + ((hash << 5) - hash);
  }
  return COURSE_ACCENTS[Math.abs(hash) % COURSE_ACCENTS.length];
};

/** Horario semanal del estudiante a partir de los bloques estructurados. */
export const StudentSchedulePanel = ({ entries }: StudentSchedulePanelProps) => {
  if (entries.length === 0) {
    return (
      <p className="student-schedule-empty">
        Sin horario registrado para el periodo vigente.
      </p>
    );
  }

  return (
    <div
      className="student-schedule-grid"
      role="region"
      aria-label="Horario semanal del estudiante"
      tabIndex={0}
    >
      {DAYS
        .filter((day) => day.key !== 'SABADO'
          || entries.some((entry) => normalizeDay(entry.day) === 'SABADO'))
        .map((day) => {
          const blocks = entries
            .filter((entry) => normalizeDay(entry.day) === day.key)
            .sort((a, b) => (a.startTime ?? '').localeCompare(b.startTime ?? ''));

          return (
            <section className="student-schedule-day" key={day.key} aria-label={day.label}>
              <div className="student-schedule-day__head">
                <h4 className="student-schedule-day__title">{day.label}</h4>
                <span className="student-schedule-day__count">{blocks.length}</span>
              </div>
              {blocks.length === 0 ? (
                <span className="student-schedule-day__empty">Sin clases</span>
              ) : (
                blocks.map((block) => (
                  <article
                    className="student-schedule-block"
                    key={`${day.key}-${block.startTime}-${block.courseCode}`}
                    aria-label={`${block.courseCode} ${block.courseName}, ${block.startTime} a ${block.endTime}`}
                    style={{ '--course-accent': accentFor(block.courseCode) } as CSSProperties}
                  >
                    <span className="student-schedule-block__time">
                      {block.startTime} - {block.endTime}
                    </span>
                    <strong className="student-schedule-block__code">{block.courseCode}</strong>
                    <span className="student-schedule-block__name">{block.courseName}</span>
                    {block.classroom && (
                      <small className="student-schedule-block__meta">
                        {/^aula\b/i.test(block.classroom.trim())
                          ? block.classroom
                          : `Aula ${block.classroom}`}
                      </small>
                    )}
                  </article>
                ))
              )}
            </section>
          );
        })}
    </div>
  );
};
