/**
 * Normaliza fechas enviadas por la API.
 *
 * El backend serializa `LocalDateTime` sin zona horaria, pero los valores se
 * almacenan en UTC. `new Date("2026-11-26T18:23:26")` los interpretaría como
 * hora local; añadimos `Z` cuando la cadena no trae offset.
 */
export const parseApiDate = (value?: string | null): Date | null => {
  if (!value) return null;
  const hasZone = /(?:Z|[+-]\d{2}:?\d{2})$/i.test(value);
  const date = new Date(hasZone ? value : `${value}Z`);
  return Number.isNaN(date.getTime()) ? null : date;
};

/** Fecha de hoy en la zona horaria local (no en UTC). */
export const todayLocalIso = (date = new Date()): string => {
  const local = new Date(date.getTime() - date.getTimezoneOffset() * 60_000);
  return local.toISOString().slice(0, 10);
};

export const formatApiDateTime = (value?: string | null): string => {
  const date = parseApiDate(value);
  return date
    ? date.toLocaleString('es-PE', { dateStyle: 'medium', timeStyle: 'short' })
    : '—';
};
