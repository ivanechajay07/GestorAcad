import { parseCsv } from './csv';

export interface ImportedGradeRow {
  code: string;
  score: number;
  observation: string;
}

export interface GradesImportResult {
  rows: ImportedGradeRow[];
  errors: string[];
}

export interface ImportStudentRef {
  studentId: number;
  studentCode?: string | null;
  studentName?: string | null;
  score?: number | null;
  observation?: string | null;
}

export interface GradesImportPreviewRow {
  studentId: number;
  studentCode: string;
  studentName: string;
  score: number;
  observation: string;
  previousScore: number | null;
  previousObservation: string | null;
}

export interface GradesImportPreview {
  rows: GradesImportPreviewRow[];
  errors: string[];
  unknownCodes: string[];
}

const HEADER_PATTERN = /(c[oó]digo|code|estudiante|student|nota|score)/i;

/**
 * Interpreta una planilla CSV de notas. Acepta:
 * - código, nota, observación
 * - código, estudiante, nota, observación
 * La cabecera es opcional.
 */
export const parseGradesCsv = (text: string, maxScore = 20): GradesImportResult => {
  const table = parseCsv(text);
  const errors: string[] = [];
  const rows: ImportedGradeRow[] = [];
  const seenCodes = new Set<string>();

  if (table.length === 0) {
    return { rows, errors: ['El contenido CSV está vacío.'] };
  }

  const startIndex = HEADER_PATTERN.test(table[0].join(' ')) ? 1 : 0;

  for (let index = startIndex; index < table.length; index += 1) {
    const cells = table[index];
    const line = index + 1;
    if (cells.every((cell) => cell.trim() === '')) continue;

    let code = '';
    let scoreText = '';
    let observation = '';

    if (cells.length >= 4) {
      [code, , scoreText] = cells;
      observation = cells.slice(3).join(', ').trim();
    } else if (cells.length === 3) {
      [code, scoreText] = cells;
      observation = cells[2].trim();
    } else if (cells.length === 2) {
      [code, scoreText] = cells;
    } else {
      errors.push(`Fila ${line}: se esperaba al menos código y nota.`);
      continue;
    }

    code = code.trim();
    if (!code) {
      errors.push(`Fila ${line}: el código del estudiante está vacío.`);
      continue;
    }

    const normalizedCode = code.toLocaleLowerCase();
    if (seenCodes.has(normalizedCode)) {
      errors.push(`Fila ${line}: el código ${code} está repetido.`);
      continue;
    }
    seenCodes.add(normalizedCode);

    const score = Number(scoreText.replace(',', '.').replace(/\s/g, ''));
    if (!Number.isFinite(score)) {
      errors.push(`Fila ${line}: la nota "${scoreText}" no es válida.`);
      continue;
    }
    if (score < 0 || score > maxScore) {
      errors.push(`Fila ${line}: la nota ${score} debe estar entre 0 y ${maxScore}.`);
      continue;
    }

    rows.push({ code, score, observation });
  }

  if (rows.length === 0 && errors.length === 0) {
    errors.push('No se encontraron notas para importar.');
  }

  return { rows, errors };
};

/**
 * Cruza las filas del CSV con los estudiantes de la evaluación y genera
 * una previsualización con la nota anterior y los códigos desconocidos.
 */
export const previewGradesImport = (
  text: string,
  maxScore: number,
  students: ImportStudentRef[]
): GradesImportPreview => {
  const parsed = parseGradesCsv(text, maxScore);
  const byCode = new Map<string, ImportStudentRef>();
  for (const student of students) {
    if (student.studentCode) {
      byCode.set(student.studentCode.toLocaleLowerCase(), student);
    }
  }

  const rows: GradesImportPreviewRow[] = [];
  const unknownCodes: string[] = [];
  for (const row of parsed.rows) {
    const student = byCode.get(row.code.toLocaleLowerCase());
    if (!student) {
      unknownCodes.push(row.code);
      continue;
    }
    rows.push({
      studentId: student.studentId,
      studentCode: student.studentCode ?? row.code,
      studentName: student.studentName ?? '',
      score: row.score,
      observation: row.observation,
      previousScore: student.score ?? null,
      previousObservation: student.observation ?? null,
    });
  }

  return {
    rows,
    errors: [
      ...parsed.errors,
      ...unknownCodes.map((code) => `El código ${code} no pertenece a esta evaluación.`),
    ],
    unknownCodes,
  };
};
