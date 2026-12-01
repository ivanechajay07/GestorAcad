import { useEffect } from 'react';

export const APP_DOCUMENT_TITLE = 'GESTORACAD';

/**
 * Actualiza el título del documento mientras la vista está montada.
 * Centraliza el sufijo institucional para no repetirlo en cada página.
 */
export const useDocumentTitle = (title?: string | null): void => {
  useEffect(() => {
    if (typeof document === 'undefined' || !title) return;
    document.title = `${title} · ${APP_DOCUMENT_TITLE}`;
  }, [title]);
};
