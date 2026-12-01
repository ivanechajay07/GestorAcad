import type { GradebookDto, GradebookStudentDto } from '../services/portalService';
import type { CsvCell } from './csv';

const round2 = (value: number): number => Math.round((value + Number.EPSILON) * 100) / 100;

const sanitize = (value: string): string => {
  if (/^[=+\-@]/.test(value.trimStart())) {
    return `'${value}`;
  }
  return value;
};

const scoreLabel = (score: number | null): string =>
  score == null ? '' : score.toFixed(2).replace('.', ',');

const statusLabel = (row: GradebookStudentDto): string => {
  if (row.average == null) return 'Sin nota';
  return row.approved ? 'Aprobado' : 'Desaprobado';
};

/** Recalcula el promedio ponderado de una fila con las notas actuales. */
export const calculateStudentAverage = (
  book: GradebookDto,
  grades: Map<number, number | null>
): number | null => {
  let weighted = 0;
  let graded = 0;
  for (const evaluation of book.evaluations) {
    const score = grades.get(evaluation.id);
    if (score == null || evaluation.maxScore <= 0 || evaluation.weight <= 0) continue;
    weighted += (score / evaluation.maxScore) * 20 * (evaluation.weight / 100);
    graded += 1;
  }
  if (graded === 0 || book.totalWeight <= 0) return null;
  return round2(weighted / (book.totalWeight / 100));
};

/** Aplica una nota sobre una copia inmutable del libro y recalcula contadores. */
export const applyGradebookScore = (
  book: GradebookDto,
  studentId: number,
  evaluationId: number,
  score: number | null
): GradebookDto => {
  const students = book.students.map((row) => {
    if (row.studentId !== studentId) return row;
    const scores = new Map<number, number | null>();
    const grades = row.grades.map((cell) => {
      if (cell.evaluationId !== evaluationId) {
        scores.set(cell.evaluationId, cell.score);
        return cell;
      }
      scores.set(evaluationId, score);
      return { ...cell, score, graded: score != null };
    });
    const average = calculateStudentAverage(book, scores);
    const gradedCount = grades.filter((cell) => cell.score != null).length;
    return {
      ...row,
      grades,
      average,
      approved: average == null ? null : average >= book.minimumGrade,
      gradedCount,
      pendingCount: Math.max(0, book.evaluations.length - gradedCount),
      complete: gradedCount === book.evaluations.length,
      hasGrades: gradedCount > 0,
    };
  });

  const evaluations = book.evaluations.map((evaluation) => {
    const gradedCount = students.filter((row) => (
      row.grades.some((cell) => cell.evaluationId === evaluation.id && cell.score != null)
    )).length;
    return {
      ...evaluation,
      gradedCount,
      pendingCount: Math.max(0, students.length - gradedCount),
    };
  });

  return { ...book, students, evaluations, studentCount: students.length };
};

/** Construye la matriz CSV del libro, compatible con Excel en español. */
export const buildGradebookCsv = (book: GradebookDto): CsvCell[][] => {
  const rows: CsvCell[][] = [
    ['Libro de notas'],
    ['Periodo', sanitize(book.periodCode), 'Curso', sanitize(`${book.courseCode} · ${book.courseName}`)],
    ['Sección', sanitize(book.sectionCode), 'Acta', book.actaStatus],
    ['Peso total', scoreLabel(book.totalWeight), 'Nota mínima', scoreLabel(book.minimumGrade)],
    [],
  ];

  rows.push([
    'Código',
    'Estudiante',
    ...book.evaluations.map((evaluation) => sanitize(
      `${evaluation.name} (${scoreLabel(evaluation.weight)}%)`
      + (evaluation.published ? '' : ' [NO PUBLICADA]')
    )),
    'Promedio',
    'Estado',
    'Calificadas',
  ]);

  for (const row of book.students) {
    const scores = new Map(row.grades.map((cell) => [cell.evaluationId, cell.score]));
    rows.push([
      sanitize(row.studentCode),
      sanitize(row.studentName),
      ...book.evaluations.map((evaluation) => {
        const score = scores.get(evaluation.id) ?? null;
        return score == null ? '' : scoreLabel(score);
      }),
      row.average == null ? '' : scoreLabel(row.average),
      statusLabel(row),
      `${row.gradedCount}/${book.evaluations.length}`,
    ]);
  }

  return rows;
};

/** Nombre de archivo seguro para la exportación del libro. */
export const gradebookFileName = (book: GradebookDto): string => {
  const base = `libro_${book.courseCode}-${book.sectionCode}_${book.periodCode}`
    .replace(/[^a-zA-Z0-9._-]+/g, '_');
  return `${base}.csv`;
};
