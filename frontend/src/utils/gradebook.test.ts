import { describe, expect, it } from 'vitest';
import type { GradebookDto } from '../services/portalService';
import { toCsv } from './csv';
import {
  applyGradebookScore,
  buildGradebookCsv,
  calculateStudentAverage,
  gradebookFileName,
} from './gradebook';

const makeBook = (): GradebookDto => ({
  sectionId: 1,
  periodCode: '2026-II',
  courseCode: 'MAT-101',
  courseName: 'Matemática I',
  sectionCode: 'A',
  schedule: 'LUN-MIE 08:00-10:00',
  actaStatus: 'ABIERTA',
  minimumGrade: 11,
  totalWeight: 100,
  weightsComplete: true,
  editable: true,
  studentCount: 2,
  evaluationCount: 2,
  evaluations: [
    {
      id: 1,
      name: 'Práctica 1',
      type: 'PRACTICA',
      weight: 40,
      maxScore: 20,
      published: true,
      gradedCount: 1,
      pendingCount: 1,
    },
    {
      id: 2,
      name: 'Examen final',
      type: 'FINAL',
      weight: 60,
      maxScore: 20,
      published: false,
      gradedCount: 1,
      pendingCount: 1,
    },
  ],
  students: [
    {
      studentId: 1,
      studentCode: '2026-0001',
      studentName: 'Lucía Vega',
      average: 15,
      approved: true,
      gradedCount: 2,
      pendingCount: 0,
      complete: true,
      hasGrades: true,
      grades: [
        { evaluationId: 1, score: 15, observation: null, graded: true },
        { evaluationId: 2, score: 15, observation: null, graded: true },
      ],
    },
    {
      studentId: 2,
      studentCode: '2026-0002',
      studentName: 'Luis Gómez',
      average: null,
      approved: null,
      gradedCount: 0,
      pendingCount: 2,
      complete: false,
      hasGrades: false,
      grades: [
        { evaluationId: 1, score: null, observation: null, graded: false },
        { evaluationId: 2, score: null, observation: null, graded: false },
      ],
    },
  ],
});

describe('calculateStudentAverage', () => {
  it('calcula el promedio ponderado con los pesos configurados', () => {
    const book = makeBook();
    const grades = new Map<number, number | null>([[1, 15], [2, 18]]);

    expect(calculateStudentAverage(book, grades)).toBe(16.8);
  });

  it('devuelve null cuando el estudiante no tiene notas', () => {
    const book = makeBook();

    expect(calculateStudentAverage(book, new Map())).toBeNull();
    expect(calculateStudentAverage(book, new Map([[1, null], [2, null]]))).toBeNull();
  });

  it('ignora evaluaciones con peso cero y no altera el promedio', () => {
    const book = makeBook();
    book.evaluations = [
      ...book.evaluations,
      {
        id: 3,
        name: 'Participación',
        type: 'OTRO',
        weight: 0,
        maxScore: 20,
        published: true,
        gradedCount: 1,
        pendingCount: 0,
      },
    ];
    const grades = new Map<number, number | null>([[1, 15], [2, 18], [3, 0]]);

    expect(calculateStudentAverage(book, grades)).toBe(16.8);
  });

  it('devuelve null si no hay peso total configurado', () => {
    const book = makeBook();
    book.totalWeight = 0;

    expect(calculateStudentAverage(book, new Map([[1, 15]]))).toBeNull();
  });
});

describe('applyGradebookScore', () => {
  it('actualiza la celda, el promedio y los contadores sin mutar el libro original', () => {
    const book = makeBook();
    const updated = applyGradebookScore(book, 2, 1, 18);

    expect(updated).not.toBe(book);
    expect(updated.students).not.toBe(book.students);
    // Inmutabilidad: el libro original conserva sus valores.
    expect(book.students[1].grades[0].score).toBeNull();
    expect(book.students[1].average).toBeNull();
    expect(book.evaluations[0].gradedCount).toBe(1);

    const row = updated.students[1];
    expect(row.grades[0].score).toBe(18);
    expect(row.grades[0].graded).toBe(true);
    // 18 * 40 % = 7.2 sobre el 100 % de peso configurado.
    expect(row.average).toBe(7.2);
    expect(row.approved).toBe(false);
    expect(row.gradedCount).toBe(1);
    expect(row.pendingCount).toBe(1);
    expect(row.complete).toBe(false);
    expect(row.hasGrades).toBe(true);

    expect(updated.evaluations[0].gradedCount).toBe(2);
    expect(updated.evaluations[0].pendingCount).toBe(0);
    expect(updated.evaluations[1].gradedCount).toBe(1);
    expect(updated.evaluations[1].pendingCount).toBe(1);
    expect(updated.studentCount).toBe(2);
  });

  it('al limpiar una nota recalcula el promedio restante', () => {
    const book = makeBook();
    const updated = applyGradebookScore(book, 1, 1, null);

    const row = updated.students[0];
    expect(row.grades[0].score).toBeNull();
    expect(row.grades[0].graded).toBe(false);
    // Solo queda el examen final (15 * 60 %).
    expect(row.average).toBe(9);
    expect(row.approved).toBe(false);
    expect(row.gradedCount).toBe(1);
    expect(row.pendingCount).toBe(1);

    expect(updated.evaluations[0].gradedCount).toBe(0);
    expect(updated.evaluations[0].pendingCount).toBe(2);
  });
});

describe('buildGradebookCsv', () => {
  it('genera cabeceras, filas, nota vacía y marca las evaluaciones no publicadas', () => {
    const rows = buildGradebookCsv(makeBook());

    expect(rows[0]).toEqual(['Libro de notas']);
    expect(rows[1]).toEqual(['Periodo', '2026-II', 'Curso', 'MAT-101 · Matemática I']);
    expect(rows[2]).toEqual(['Sección', 'A', 'Acta', 'ABIERTA']);
    expect(rows[3]).toEqual(['Peso total', '100,00', 'Nota mínima', '11,00']);
    expect(rows[5]).toEqual([
      'Código',
      'Estudiante',
      'Práctica 1 (40,00%)',
      'Examen final (60,00%) [NO PUBLICADA]',
      'Promedio',
      'Estado',
      'Calificadas',
    ]);
    expect(rows[6]).toEqual([
      '2026-0001',
      'Lucía Vega',
      '15,00',
      '15,00',
      '15,00',
      'Aprobado',
      '2/2',
    ]);
    expect(rows[7]).toEqual([
      '2026-0002',
      'Luis Gómez',
      '', // nota vacía
      '',
      '',
      'Sin nota',
      '0/2',
    ]);
  });

  it('usa punto y coma como separador con coma decimal para Excel en español', () => {
    const csv = toCsv(buildGradebookCsv(makeBook()), ';');

    expect(csv).toContain('"Código";"Estudiante";"Práctica 1 (40,00%)"');
    expect(csv).toContain('"2026-0001";"Lucía Vega";"15,00";"15,00";"15,00";"Aprobado";"2/2"');
    expect(csv.split('\r\n')).toHaveLength(8);
  });

  it('sanitiza fórmulas al inicio de celdas de texto', () => {
    const book = makeBook();
    book.courseCode = '=CMD|calc';
    book.evaluations[0].name = '-Práctica';
    book.students[0].studentCode = '@CODE';
    book.students[0].studentName = '+Lucía';

    const rows = buildGradebookCsv(book);

    expect(rows[1][3]).toBe("'=CMD|calc · Matemática I");
    expect(rows[5][2]).toBe("'-Práctica (40,00%)");
    expect(rows[6][0]).toBe("'@CODE");
    expect(rows[6][1]).toBe("'+Lucía");
  });
});

describe('gradebookFileName', () => {
  it('construye un nombre seguro para el archivo CSV', () => {
    expect(gradebookFileName(makeBook())).toBe('libro_MAT-101-A_2026-II.csv');
  });

  it('reemplaza caracteres no permitidos por guiones bajos', () => {
    const book = makeBook();
    book.courseCode = 'MAT/101';
    book.sectionCode = 'A B';
    book.periodCode = '2026 II';

    expect(gradebookFileName(book)).toBe('libro_MAT_101-A_B_2026_II.csv');
  });
});
