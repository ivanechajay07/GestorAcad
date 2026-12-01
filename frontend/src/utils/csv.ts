export type CsvCell = string | number | null | undefined;

const FORMULA_PREFIX = /^[\t\r\n ]*[=+@-]/;
const PLAIN_NUMBER = /^-?\d+(?:\.\d+)?$/;

const sanitizeCsvCell = (cell: CsvCell): string => {
  const text = String(cell ?? '');
  const trimmed = text.trim();
  if (typeof cell === 'number' || trimmed === '-' || PLAIN_NUMBER.test(trimmed)) {
    return text;
  }
  return FORMULA_PREFIX.test(text) ? `'${text}` : text;
};

/** Construye el contenido CSV escapando comillas, separadores y fórmulas peligrosas. */
export const toCsv = (rows: CsvCell[][], delimiter = ','): string =>
  rows
    .map((row) =>
      row.map((cell) => `"${sanitizeCsvCell(cell).replace(/"/g, '""')}"`).join(delimiter),
    )
    .join('\r\n');

/**
 * Lee un CSV simple con soporte para comillas, comas y punto y coma.
 * Devuelve una matriz de celdas sin filas completamente vacías.
 */
export const parseCsv = (text: string): string[][] => {
  const rows: string[][] = [];
  let row: string[] = [];
  let cell = '';
  let inQuotes = false;
  const firstLine = text.split(/\r?\n/)[0] ?? '';
  const delimiter = firstLine.includes(';') ? ';' : ',';

  const pushCell = () => {
    row.push(cell.trim());
    cell = '';
  };

  const pushRow = () => {
    pushCell();
    if (row.some((value) => value.length > 0)) {
      rows.push(row);
    }
    row = [];
  };

  for (let index = 0; index < text.length; index += 1) {
    const char = text[index];

    if (inQuotes) {
      if (char === '"') {
        if (text[index + 1] === '"') {
          cell += '"';
          index += 1;
        } else {
          inQuotes = false;
        }
      } else {
        cell += char;
      }
      continue;
    }

    if (char === '"') {
      inQuotes = true;
    } else if (char === delimiter) {
      pushCell();
    } else if (char === '\n' || char === '\r') {
      if (char === '\r' && text[index + 1] === '\n') {
        index += 1;
      }
      pushRow();
    } else {
      cell += char;
    }
  }

  if (cell.length > 0 || row.length > 0) {
    pushRow();
  }

  return rows;
};

/** Descarga una matriz de datos como CSV UTF-8. */
export const downloadCsv = (filename: string, rows: CsvCell[][], delimiter = ','): void => {
  const blob = new Blob([`\uFEFF${toCsv(rows, delimiter)}`], { type: 'text/csv;charset=utf-8;' });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  link.rel = 'noopener';
  document.body.appendChild(link);
  link.click();
  link.remove();
  window.setTimeout(() => URL.revokeObjectURL(url), 1500);
};
