import { describe, expect, it } from 'vitest';
import { buildStudentCalendar } from './studentCalendar';
import type { PortalTaskDto, StudentPortalDto } from '../services/portalService';

const data = {
  code: '2023-010482',
  firstName: 'Lucía',
  lastName: 'Vega',
  currentCycle: 6,
  approvedCredits: 118,
  weightedAverage: 17.85,
  condition: 'REGULAR',
  periodCode: '2026-II',
  periodStart: '2026-08-17',
  periodEnd: '2026-12-20',
  enrollmentStart: '2026-08-01',
  enrollmentEnd: '2026-08-10',
  courses: [
    {
      periodCode: '2026-II',
      courseCode: 'MAT-101',
      courseName: 'Matemática I',
      sectionCode: 'A',
      sectionId: 1,
      credits: 4,
      status: 'MATRICULADO',
      actaStatus: 'ABIERTA',
      average: 15,
      approved: null,
      present: 3,
      absent: 1,
      late: 0,
      grades: [
        {
          evaluationName: 'Examen final',
          type: 'FINAL',
          weight: 100,
          score: 15,
          maxScore: 20,
          date: '2026-11-20',
        },
      ],
    },
  ],
} as StudentPortalDto;

const task: PortalTaskDto = {
  id: 2,
  sectionId: 1,
  courseCode: 'MAT-101',
  courseName: 'Matemática I',
  sectionCode: 'A',
  title: 'Práctica 2',
  instructions: 'Resolver ejercicios.',
  dueDate: '2026-12-03',
  maxScore: 20,
  publishedBy: 'carlos',
  publishedAt: '2026-11-26T10:00:00',
  submissionCount: 0,
};

describe('buildStudentCalendar', () => {
  it('combina evaluaciones, tareas y fechas del periodo', () => {
    const events = buildStudentCalendar(data, [task]);

    expect(events.map((event) => event.type)).toEqual([
      'MATRICULA',
      'MATRICULA',
      'PERIODO',
      'EVALUACION',
      'TAREA',
      'PERIODO',
    ]);
    expect(events[0].date).toBe('2026-08-01');
    expect(events[3].title).toBe('Examen final');
    expect(events[4].title).toBe('Práctica 2');
  });

  it('devuelve una lista vacía sin datos', () => {
    expect(buildStudentCalendar(null, [])).toEqual([]);
  });
});
