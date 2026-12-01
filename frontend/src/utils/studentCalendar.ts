import type { PortalTaskDto, StudentPortalDto } from '../services/portalService';

export type CalendarEventType = 'EVALUACION' | 'TAREA' | 'PERIODO' | 'MATRICULA';

export interface StudentCalendarEvent {
  id: string;
  date: string;
  type: CalendarEventType;
  title: string;
  detail: string;
  link?: string;
}

/** Construye el calendario académico del estudiante con datos reales del portal. */
export const buildStudentCalendar = (
  data: StudentPortalDto | null,
  tasks: PortalTaskDto[]
): StudentCalendarEvent[] => {
  const events: StudentCalendarEvent[] = [];
  if (!data) return events;

  data.courses.forEach((course) => {
    course.grades.forEach((grade, index) => {
      if (!grade.date) return;
      events.push({
        id: `evaluation-${course.sectionId}-${index}`,
        date: grade.date,
        type: 'EVALUACION',
        title: grade.evaluationName,
        detail: `${course.courseCode}-${course.sectionCode} · ${course.courseName} · Peso ${grade.weight}%`,
      });
    });
  });

  tasks.forEach((task) => {
    events.push({
      id: `task-${task.id}`,
      date: task.dueDate,
      type: 'TAREA',
      title: task.title,
      detail: `${task.courseCode}-${task.sectionCode} · ${task.courseName}`,
      link: '/my-progress?view=trabajo',
    });
  });

  if (data.periodStart) {
    events.push({
      id: 'period-start',
      date: data.periodStart,
      type: 'PERIODO',
      title: 'Inicio del periodo',
      detail: data.periodCode ? `Periodo ${data.periodCode}` : 'Inicio de clases',
    });
  }
  if (data.periodEnd) {
    events.push({
      id: 'period-end',
      date: data.periodEnd,
      type: 'PERIODO',
      title: 'Fin del periodo',
      detail: data.periodCode ? `Periodo ${data.periodCode}` : 'Cierre del periodo',
    });
  }
  if (data.enrollmentStart) {
    events.push({
      id: 'enrollment-start',
      date: data.enrollmentStart,
      type: 'MATRICULA',
      title: 'Inicio de matrícula',
      detail: data.periodCode ? `Matrícula ${data.periodCode}` : 'Ventana de matrícula',
    });
  }
  if (data.enrollmentEnd) {
    events.push({
      id: 'enrollment-end',
      date: data.enrollmentEnd,
      type: 'MATRICULA',
      title: 'Fin de matrícula',
      detail: data.periodCode ? `Matrícula ${data.periodCode}` : 'Ventana de matrícula',
    });
  }

  return events.sort((a, b) => a.date.localeCompare(b.date) || a.title.localeCompare(b.title));
};
