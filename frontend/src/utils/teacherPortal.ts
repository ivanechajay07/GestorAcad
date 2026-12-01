import type { TeacherSectionDto } from '../services/portalService';

export interface TeacherSectionFilters {
  query: string;
  period: string;
  status: string;
}

export type TeacherSectionFocus = 'all' | 'grading' | 'justifications' | 'acts' | 'today';

export interface TeacherScheduleEntry {
  day: string;
  startTime: string;
  endTime: string;
  classroom?: string | null;
  courseCode: string;
  courseName: string;
  sectionCode: string;
}

export interface TeacherTotals {
  students: number;
  evaluations: number;
  pendingActs: number;
  withoutStudents: number;
  pendingSubmissions: number;
  pendingJustifications: number;
  sectionsWithGrading: number;
  sectionsWithJustifications: number;
}

const normalizeText = (value: string): string =>
  value
    .toLocaleLowerCase()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '');

const DAY_KEYS = ['DOM', 'LUN', 'MAR', 'MIE', 'JUE', 'VIE', 'SAB'] as const;

const DAY_MATCHERS: Record<string, string[]> = {
  DOM: ['DOM'],
  LUN: ['LUN'],
  MAR: ['MAR'],
  MIE: ['MIE'],
  JUE: ['JUE'],
  VIE: ['VIE'],
  SAB: ['SAB'],
};

/** Día actual calculado una sola vez al cargar el módulo. */
export const TODAY_DAY_KEY = DAY_KEYS[new Date().getDay()];

/** Indica si el horario textual de una sección incluye el día indicado. */
export const scheduleIncludesDay = (schedule: string | undefined, dayKey: string): boolean => {
  if (!schedule) return false;
  const normalized = normalizeText(schedule).toUpperCase();
  return (DAY_MATCHERS[dayKey] ?? []).some((token) => normalized.includes(token));
};

/** Secciones que tienen clase el día actual. */
export const teacherTodaySections = (sections: TeacherSectionDto[]): TeacherSectionDto[] =>
  sections.filter((section) => scheduleIncludesDay(section.schedule, TODAY_DAY_KEY));

const DAY_NAME_MAP: Record<string, string> = {
  LUN: 'LUNES',
  MAR: 'MARTES',
  MIE: 'MIERCOLES',
  JUE: 'JUEVES',
  VIE: 'VIERNES',
  SAB: 'SABADO',
  DOM: 'DOMINGO',
};

/** Convierte los horarios textuales de las secciones en bloques semanales. */
export const teacherScheduleEntries = (sections: TeacherSectionDto[]): TeacherScheduleEntry[] => {
  const entries: TeacherScheduleEntry[] = [];

  sections.forEach((section) => {
    if (!section.schedule) return;

    section.schedule.split(/[·,;/]+/).forEach((part) => {
      const match = part.trim().match(
        /^([A-ZÁÉÍÓÚ]+)(?:\s*-\s*([A-ZÁÉÍÓÚ]+))?\s+(\d{1,2}:\d{2})\s*-\s*(\d{1,2}:\d{2})/i
      );
      if (!match) return;

      const [, startDayRaw, endDayRaw, startTime, endTime] = match;
      const days = new Set(
        [startDayRaw, endDayRaw]
          .filter(Boolean)
          .map((day) => normalizeText(day).toUpperCase())
      );

      days.forEach((day) => {
        const fullDay = DAY_NAME_MAP[day];
        if (!fullDay) return;
        entries.push({
          day: fullDay,
          startTime: startTime.padStart(5, '0'),
          endTime: endTime.padStart(5, '0'),
          classroom: section.classroom,
          courseCode: section.courseCode,
          courseName: section.courseName,
          sectionCode: section.sectionCode,
        });
      });
    });
  });

  return entries.sort((a, b) => a.startTime.localeCompare(b.startTime) || a.courseCode.localeCompare(b.courseCode));
};

/** Periodos presentes en la carga lectiva, del más reciente al más antiguo. */
export const teacherPeriods = (sections: TeacherSectionDto[]): string[] =>
  Array.from(new Set(sections.map((section) => section.periodCode)))
    .sort((a, b) => b.localeCompare(a));

/** Filtra las secciones por texto, periodo, estado del acta y foco de pendientes. */
export const filterTeacherSections = (
  sections: TeacherSectionDto[],
  filters: TeacherSectionFilters,
  focus: TeacherSectionFocus = 'all'
): TeacherSectionDto[] => {
  const term = normalizeText(filters.query.trim());
  return sections.filter((section) => {
    const matchesQuery = !term
      || normalizeText(`${section.courseCode} ${section.courseName}`).includes(term);
    const matchesPeriod = !filters.period || filters.period === 'ALL'
      || section.periodCode === filters.period;
    const matchesStatus = !filters.status || filters.status === 'ALL'
      || section.actaStatus === filters.status;
    const matchesFocus = focus === 'all'
      || (focus === 'grading' && (section.pendingSubmissions ?? 0) > 0)
      || (focus === 'justifications' && (section.pendingJustifications ?? 0) > 0)
      || (focus === 'acts' && section.actaStatus !== 'CERRADA')
      || (focus === 'today' && scheduleIncludesDay(section.schedule, TODAY_DAY_KEY));
    return matchesQuery && matchesPeriod && matchesStatus && matchesFocus;
  });
};

/** Totales de la carga lectiva para el resumen del docente. */
export const teacherTotals = (sections: TeacherSectionDto[]): TeacherTotals => ({
  students: sections.reduce((sum, section) => sum + section.students, 0),
  evaluations: sections.reduce((sum, section) => sum + section.evaluations, 0),
  pendingActs: sections.filter((section) => section.actaStatus !== 'CERRADA').length,
  withoutStudents: sections.filter((section) => section.students === 0).length,
  pendingSubmissions: sections.reduce((sum, section) => sum + (section.pendingSubmissions ?? 0), 0),
  pendingJustifications: sections.reduce((sum, section) => sum + (section.pendingJustifications ?? 0), 0),
  sectionsWithGrading: sections.filter((section) => (section.pendingSubmissions ?? 0) > 0).length,
  sectionsWithJustifications: sections.filter((section) => (section.pendingJustifications ?? 0) > 0).length,
});
