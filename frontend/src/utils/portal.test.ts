import { describe, expect, it } from 'vitest';
import type { PortalCourseDto, PortalGradeDto } from '../services/portalService';
import {
  attendanceRate,
  averageByPeriod,
  buildStudentAlerts,
  conditionLabel,
  courseAverage,
  courseAverageStatus,
  evaluationTypeLabel,
  filterHistory,
  globalAttendance,
  gradeProgress,
  periodAverage,
  projectedCourseAverage,
  requiredPendingAverage,
  reviewStatusSummary,
  totalEvaluationWeight,
} from './portal';

const course = (overrides: Partial<PortalCourseDto> = {}): PortalCourseDto => ({
  periodCode: '2026-II',
  courseCode: 'MAT-101',
  courseName: 'Matemática I',
  sectionCode: 'A',
  sectionId: 1,
  credits: 4,
  status: 'MATRICULADO',
  actaStatus: 'ABIERTA',
  average: null,
  approved: null,
  present: 0,
  absent: 0,
  late: 0,
  grades: [],
  ...overrides,
});

const grade = (overrides: Partial<PortalGradeDto> = {}): PortalGradeDto => ({
  evaluationName: 'Examen final',
  type: 'PRACTICA',
  weight: 100,
  score: 15,
  maxScore: 20,
  ...overrides,
});

describe('utilidades del portal del estudiante', () => {
  it('traduce los tipos de evaluación y las condiciones académicas', () => {
    expect(evaluationTypeLabel('PRACTICA')).toBe('Práctica');
    expect(evaluationTypeLabel('parcial')).toBe('Parcial');
    expect(evaluationTypeLabel('FINAL')).toBe('Final');
    expect(evaluationTypeLabel('OTRO')).toBe('Otra');
    expect(evaluationTypeLabel('desconocido')).toBe('Desconocido');
    expect(evaluationTypeLabel('')).toBe('Evaluación');

    expect(conditionLabel('REGULAR')).toBe('Regular');
    expect(conditionLabel('observado')).toBe('Observado');
    expect(conditionLabel('TERCIO_SUPERIOR')).toBe('Tercio superior');
    expect(conditionLabel('QUINTO_SUPERIOR')).toBe('Quinto superior');
    expect(conditionLabel(null)).toBe('Sin condición');
  });

  it('calcula la asistencia contando presentes y tardanzas', () => {
    expect(attendanceRate({ present: 8, absent: 2, late: 0 })).toBe(80);
    expect(attendanceRate({ present: 1, absent: 1, late: 1 })).toBe(67);
    expect(attendanceRate({ present: 0, absent: 0, late: 0 })).toBeNull();
  });

  it('acumula la asistencia de todos los cursos y calcula el promedio del periodo', () => {
    const courses = [
      course({ present: 8, absent: 2, late: 0, average: 15 }),
      course({ courseCode: 'COM-101', present: 2, absent: 0, late: 0, average: 17 }),
    ];

    expect(globalAttendance(courses)).toBe(83);
    expect(globalAttendance([])).toBeNull();
    expect(periodAverage(courses)).toBe(16);
    expect(periodAverage([course()])).toBeNull();
    expect(
      periodAverage([course({ average: null, approved: null, grades: [grade({ score: 16 })] })])
    ).toBe(16);
  });

  it('calcula el progreso de una nota y el peso acumulado', () => {
    expect(gradeProgress(grade())).toBe(75);
    expect(gradeProgress(grade({ score: null }))).toBe(0);
    expect(gradeProgress(grade({ score: 25 }))).toBe(100);
    expect(totalEvaluationWeight([grade({ weight: 40 }), grade({ weight: 60 })])).toBe(100);
    expect(totalEvaluationWeight([])).toBe(0);
  });

  it('calcula el promedio parcial cuando el acta todavía está abierta', () => {
    const partial = course({ average: null, approved: null, grades: [grade()] });

    expect(courseAverage(partial)).toEqual({
      value: 15,
      kind: 'partial',
      gradedWeight: 100,
      totalWeight: 100,
    });
    expect(courseAverageStatus(partial)).toEqual({ label: 'Parcial', tone: 'partial' });
    expect(courseAverageStatus(course())).toEqual({ label: 'Sin notas', tone: 'muted' });
  });

  it('clasifica el promedio del curso con un tono visual', () => {
    expect(courseAverageStatus(course({ average: 15, approved: true }))).toEqual({
      label: 'Aprobado',
      tone: 'success',
    });
    expect(courseAverageStatus(course({ average: 8, approved: false }))).toEqual({
      label: 'Desaprobado',
      tone: 'danger',
    });
  });

  it('filtra el historial por periodo y por nombre o código del curso', () => {
    const history = [
      course({ periodCode: '2025-II', courseCode: 'MAT-101', courseName: 'Matemática I' }),
      course({ periodCode: '2026-I', courseCode: 'COM-101', courseName: 'Comunicación I' }),
      course({ periodCode: '2026-II', courseCode: 'SIS-201', courseName: 'Algoritmos' }),
    ];

    expect(filterHistory(history, '2026-I', '')).toHaveLength(1);
    expect(filterHistory(history, 'ALL', 'comunicacion')).toHaveLength(1);
    expect(filterHistory(history, 'ALL', 'matematica')).toHaveLength(1);
    expect(filterHistory(history, '2026-II', 'matematica')).toHaveLength(0);
    expect(filterHistory(history, 'ALL', '')).toHaveLength(3);
  });

  it('ordena y limita la serie de promedio por periodo', () => {
    const history = [
      course({ periodCode: '2026-II', average: 15, approved: true }),
      course({ periodCode: '2025-I', average: 12, approved: true }),
      course({ periodCode: '2025-II', average: null, approved: null, grades: [grade({ score: 18 })] }),
    ];

    expect(averageByPeriod(history)).toEqual([
      { period: '2025-I', average: 12 },
      { period: '2025-II', average: 18 },
      { period: '2026-II', average: 15 },
    ]);
  });

  it('distingue una revisión derivada a coordinación de una aprobación final', () => {
    expect(reviewStatusSummary('PENDIENTE')).toEqual({ label: 'Pendiente', variant: 'warning' });
    expect(reviewStatusSummary('APROBADA', 'Enviada a coordinación para validación')).toEqual({
      label: 'Derivada a coordinación',
      variant: 'warning',
    });
    expect(reviewStatusSummary('APROBADA', 'La nota fue corregida por coordinación académica')).toEqual({
      label: 'Derivada a coordinación',
      variant: 'warning',
    });
    expect(reviewStatusSummary('APROBADA', 'Aprobada por el docente')).toEqual({
      label: 'Aprobada',
      variant: 'success',
    });
    expect(reviewStatusSummary('APROBADA')).toEqual({ label: 'Aprobada', variant: 'success' });
  });

  it('marca como rechazada una revisión rechazada aunque tenga respuesta', () => {
    expect(reviewStatusSummary('RECHAZADA', 'La nota registrada es correcta')).toEqual({
      label: 'Rechazada',
      variant: 'danger',
    });
    expect(reviewStatusSummary('RECHAZADA')).toEqual({ label: 'Rechazada', variant: 'danger' });
  });

  it('calcula el promedio proyectado y la nota pendiente necesaria', () => {
    const simulatorCourse = course({
      grades: [
        grade({ evaluationName: 'Parcial', weight: 40, score: 16, maxScore: 20 }),
        grade({ evaluationName: 'Final', weight: 60, score: null, maxScore: 20 }),
      ],
    });

    expect(projectedCourseAverage(simulatorCourse, { 1: 14 })).toBe(14.8);
    expect(requiredPendingAverage(simulatorCourse, 14)).toBe(12.67);
    expect(requiredPendingAverage(simulatorCourse, 18)).toBe(19.33);
    expect(requiredPendingAverage(course({ grades: [grade({ score: 15 })] }), 14)).toBeNull();
  });

  it('genera alertas por asistencia, promedio y evaluaciones pendientes', () => {
    const atRisk = course({
      present: 6,
      absent: 4,
      late: 0,
      average: null,
      approved: null,
      grades: [grade({ score: 8 })],
    });
    const alerts = buildStudentAlerts([atRisk], 12);

    expect(alerts.some((alert) => alert.title.includes('Asistencia baja'))).toBe(true);
    expect(alerts.some((alert) => alert.title.includes('Promedio bajo'))).toBe(true);

    const noGrades = course({
      courseCode: 'COM-101',
      courseName: 'Comunicación I',
      present: 2,
      absent: 0,
      late: 0,
      grades: [],
    });
    expect(buildStudentAlerts([noGrades], 12)[0].title).toContain('Sin evaluaciones');

    const pending = course({
      grades: [grade({ score: null })],
    });
    expect(buildStudentAlerts([pending], 12).some((alert) => alert.title.includes('evaluación pendiente'))).toBe(true);
  });
});
