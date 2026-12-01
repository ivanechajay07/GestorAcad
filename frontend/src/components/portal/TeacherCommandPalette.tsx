import { useEffect, useId, useMemo, useRef, useState } from 'react';
import type { KeyboardEvent as ReactKeyboardEvent, ReactNode } from 'react';
import { createPortal } from 'react-dom';
import { Command, Loader2, Search, SearchX } from 'lucide-react';
import './TeacherCommandPalette.css';

/* =========================================================================
   Tipos públicos
   ========================================================================= */

export interface CommandPaletteItem {
  id: string;
  label: string;
  description?: string;
  group: string; // p. ej. 'Secciones', 'Navegación', 'Estudiantes', 'Acciones'
  keywords?: string;
  icon?: ReactNode;
  badge?: string; // texto corto a la derecha (p. ej. '2026-II', '12 estudiantes')
}

export interface TeacherCommandPaletteProps {
  open: boolean;
  onClose: () => void;
  items: CommandPaletteItem[];
  onSelect: (item: CommandPaletteItem) => void;
  placeholder?: string;
  emptyTitle?: string;
  emptyDescription?: string;
  loading?: boolean;
  /** Etiqueta accesible del diálogo. */
  title?: string;
  /** Etiqueta accesible del campo de búsqueda. */
  searchLabel?: string;
  className?: string;
}

/* =========================================================================
   Búsqueda: normalización sin tildes y agrupación con ranking estable
   ========================================================================= */

interface PaletteEntry {
  item: CommandPaletteItem;
  flatIndex: number;
  optionId: string;
}

interface PaletteSection {
  group: string;
  sectionId: string;
  entries: PaletteEntry[];
}

const normalizeText = (value: string) => (
  value
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
);

/**
 * Filtra y agrupa los comandos.
 * - Cada palabra de la consulta debe aparecer en label, description, keywords o group.
 * - El orden de los grupos sigue la primera aparición en `items` (navegación estable).
 * - Dentro de cada grupo, las coincidencias más relevantes van primero.
 */
const buildSections = (
  items: CommandPaletteItem[],
  rawQuery: string,
  idBase: string,
): PaletteSection[] => {
  const query = normalizeText(rawQuery).trim();
  const tokens = query.split(/\s+/).filter(Boolean);

  const scored: Array<{ item: CommandPaletteItem; order: number; score: number }> = [];

  items.forEach((item, order) => {
    if (tokens.length === 0) {
      scored.push({ item, order, score: 0 });
      return;
    }

    const label = normalizeText(item.label);
    const haystack = [
      label,
      normalizeText(item.description ?? ''),
      normalizeText(item.keywords ?? ''),
      normalizeText(item.group),
    ].join(' ');

    if (!tokens.every((token) => haystack.includes(token))) return;

    let score = 0;
    if (label === query) score += 100;
    else if (label.startsWith(query)) score += 50;
    else if (label.includes(query)) score += 25;

    tokens.forEach((token) => {
      if (label.startsWith(token)) score += 8;
      else if (label.includes(token)) score += 4;
    });

    scored.push({ item, order, score });
  });

  // Map conserva el orden de inserción: primer grupo que aparece en `items`.
  const grouped = new Map<
    string,
    Array<{ item: CommandPaletteItem; order: number; score: number }>
  >();

  scored.forEach((entry) => {
    const bucket = grouped.get(entry.item.group);
    if (bucket) bucket.push(entry);
    else grouped.set(entry.item.group, [entry]);
  });

  let flatIndex = 0;

  return Array.from(grouped.entries()).map(([group, entries], sectionIndex) => ({
    group,
    sectionId: `${idBase}-group-${sectionIndex}`,
    entries: entries
      .sort((a, b) => b.score - a.score || a.order - b.order)
      .map(({ item }) => {
        const index = flatIndex;
        flatIndex += 1;
        return { item, flatIndex: index, optionId: `${idBase}-opt-${index}` };
      }),
  }));
};

/* =========================================================================
   Diálogo (se monta solo cuando la paleta está abierta, así el estado
   de búsqueda y selección se reinicia de forma natural en cada apertura).
   ========================================================================= */

type PaletteDialogProps = Omit<TeacherCommandPaletteProps, 'open'>;

function TeacherCommandPaletteDialog({
  onClose,
  items,
  onSelect,
  placeholder = 'Buscar secciones, estudiantes o acciones…',
  emptyTitle = 'Sin coincidencias',
  emptyDescription = 'Prueba con otra palabra o revisa la ortografía.',
  loading = false,
  title = 'Paleta de comandos',
  searchLabel = 'Buscar en el portal docente',
  className = '',
}: PaletteDialogProps) {
  const generatedId = useId().replace(/:/g, '');
  const idBase = `teacher-command-${generatedId}`;
  const titleId = `${idBase}-title`;
  const listId = `${idBase}-list`;

  const [query, setQuery] = useState('');
  const [activeIndex, setActiveIndex] = useState(0);

  const panelRef = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLInputElement>(null);
  const bodyRef = useRef<HTMLDivElement>(null);
  const optionRefs = useRef<Array<HTMLDivElement | null>>([]);
  const onCloseRef = useRef(onClose);

  useEffect(() => {
    onCloseRef.current = onClose;
  }, [onClose]);

  const sections = useMemo(
    () => buildSections(items, query, idBase),
    [items, query, idBase],
  );

  const flat = useMemo(
    () => sections.flatMap((section) => section.entries),
    [sections],
  );

  // La selección se acota en render: si cambian los resultados, nunca apunta
  // a una opción inexistente.
  const resolvedIndex = flat.length === 0
    ? -1
    : Math.min(Math.max(activeIndex, 0), flat.length - 1);
  const activeEntry = resolvedIndex >= 0 ? flat[resolvedIndex] : undefined;
  const activeOptionId = !loading && activeEntry ? activeEntry.optionId : undefined;

  // Bloqueo de scroll, foco inicial, Escape y trampa de Tab.
  useEffect(() => {
    if (typeof document === 'undefined') return;

    const previousFocus = document.activeElement instanceof HTMLElement
      ? document.activeElement
      : null;
    const body = document.body;
    const previousOverflow = body.style.overflow;
    const previousPaddingRight = body.style.paddingRight;
    const scrollbarWidth = window.innerWidth - document.documentElement.clientWidth;

    body.style.overflow = 'hidden';
    if (scrollbarWidth > 0) {
      body.style.paddingRight = `${scrollbarWidth}px`;
    }

    const focusTimer = window.setTimeout(() => {
      inputRef.current?.focus();
      inputRef.current?.select();
    }, 30);

    const handleDocumentKeyDown = (event: KeyboardEvent) => {
      if (event.isComposing) return;

      if (event.key === 'Escape') {
        event.preventDefault();
        onCloseRef.current();
        return;
      }

      if (event.key !== 'Tab') return;

      const panel = panelRef.current;
      if (!panel) return;

      const focusables = panel.querySelectorAll<HTMLElement>(
        'input:not([disabled]), button:not([disabled]), a[href], select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])',
      );
      if (focusables.length === 0) return;

      const first = focusables[0];
      const last = focusables[focusables.length - 1];
      const activeElement = document.activeElement;

      if (!panel.contains(activeElement)) {
        event.preventDefault();
        first.focus();
        return;
      }

      if (event.shiftKey && activeElement === first) {
        event.preventDefault();
        last.focus();
      } else if (!event.shiftKey && activeElement === last) {
        event.preventDefault();
        first.focus();
      }
    };

    document.addEventListener('keydown', handleDocumentKeyDown);

    return () => {
      window.clearTimeout(focusTimer);
      document.removeEventListener('keydown', handleDocumentKeyDown);
      body.style.overflow = previousOverflow;
      body.style.paddingRight = previousPaddingRight;
      if (previousFocus?.isConnected) previousFocus.focus();
    };
  }, []);

  // La opción activa siempre queda visible dentro del scroll interno.
  useEffect(() => {
    if (resolvedIndex < 0) return;
    const body = bodyRef.current;
    const option = optionRefs.current[resolvedIndex];
    if (!body || !option) return;

    const bodyRect = body.getBoundingClientRect();
    const optionRect = option.getBoundingClientRect();
    const topBuffer = 34;
    const bottomBuffer = 8;

    if (optionRect.top < bodyRect.top + topBuffer) {
      body.scrollTop -= bodyRect.top + topBuffer - optionRect.top;
    } else if (optionRect.bottom > bodyRect.bottom - bottomBuffer) {
      body.scrollTop += optionRect.bottom - (bodyRect.bottom - bottomBuffer);
    }
  }, [resolvedIndex, flat.length]);

  const handleQueryChange = (value: string) => {
    setQuery(value);
    setActiveIndex(0);
  };

  const moveActive = (direction: 1 | -1) => {
    if (flat.length === 0) return;
    const base = resolvedIndex < 0 ? (direction > 0 ? -1 : 0) : resolvedIndex;
    setActiveIndex((base + direction + flat.length) % flat.length);
  };

  const handleSelect = (item: CommandPaletteItem) => {
    if (loading) return;
    onSelect(item);
    onClose();
  };

  const handleKeyDown = (event: ReactKeyboardEvent<HTMLDivElement>) => {
    if (event.nativeEvent.isComposing) return;
    const target = event.target as HTMLElement;

    switch (event.key) {
      case 'ArrowDown':
        event.preventDefault();
        moveActive(1);
        break;
      case 'ArrowUp':
        event.preventDefault();
        moveActive(-1);
        break;
      case 'Home':
        if (target.tagName === 'INPUT' && flat.length > 0) {
          event.preventDefault();
          setActiveIndex(0);
        }
        break;
      case 'End':
        if (target.tagName === 'INPUT' && flat.length > 0) {
          event.preventDefault();
          setActiveIndex(flat.length - 1);
        }
        break;
      case 'Enter': {
        if (target.closest('button')) return;
        if (loading || !activeEntry) return;
        event.preventDefault();
        handleSelect(activeEntry.item);
        break;
      }
      default:
        break;
    }
  };

  const hasItems = items.length > 0;
  const statusText = loading
    ? 'Cargando comandos del portal'
    : !hasItems
      ? 'Aún no hay comandos disponibles'
      : flat.length === 0
        ? 'Sin resultados'
        : `${flat.length} ${flat.length === 1 ? 'resultado disponible' : 'resultados disponibles'}`;

  return createPortal(
    <div
      className={`teacher-command-overlay${className ? ` ${className}` : ''}`}
      role="presentation"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onCloseRef.current();
      }}
    >
      <div
        ref={panelRef}
        className="teacher-command-panel"
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        onKeyDown={handleKeyDown}
      >
        <h2 id={titleId} className="teacher-command-sr-only">{title}</h2>

        <div className="teacher-command-search">
          <span className="teacher-command-search__icon" aria-hidden="true">
            <Search size={18} />
          </span>
          <input
            ref={inputRef}
            className="teacher-command-input"
            type="text"
            value={query}
            onChange={(event) => handleQueryChange(event.target.value)}
            placeholder={placeholder}
            aria-label={searchLabel}
            role="combobox"
            aria-expanded="true"
            aria-haspopup="listbox"
            aria-autocomplete="list"
            aria-controls={listId}
            aria-activedescendant={activeOptionId}
            autoComplete="off"
            autoCorrect="off"
            spellCheck={false}
          />
          <button
            type="button"
            className="teacher-command-esc"
            onClick={() => onCloseRef.current()}
            title="Cerrar paleta de comandos (Esc)"
          >
            <span className="sr-only">Cerrar paleta de comandos </span>
            <kbd>Esc</kbd>
          </button>
        </div>

        <div className="teacher-command-body" ref={bodyRef}>
          <div
            id={listId}
            className="teacher-command-list"
            role="listbox"
            aria-label="Resultados de la búsqueda"
            aria-busy={loading || undefined}
          >
            {loading ? (
              <div aria-hidden="true">
                <div className="teacher-command-loading">
                  <Loader2 size={15} className="teacher-command-spinner" />
                  <span>Cargando comandos…</span>
                </div>
                <div className="teacher-command-skeleton">
                  {[0, 1, 2, 3, 4].map((row) => (
                    <div className="teacher-command-skeleton__row" key={row}>
                      <span className="teacher-command-skeleton__icon" />
                      <span className="teacher-command-skeleton__lines">
                        <span className="teacher-command-skeleton__line" />
                        <span className="teacher-command-skeleton__line is-short" />
                      </span>
                    </div>
                  ))}
                </div>
              </div>
            ) : flat.length === 0 ? (
              <div className="teacher-command-empty" role="presentation">
                <span className="teacher-command-empty__icon" aria-hidden="true">
                  <SearchX size={20} />
                </span>
                <p className="teacher-command-empty__title">
                  {hasItems ? emptyTitle : 'Aún no hay comandos'}
                </p>
                <p className="teacher-command-empty__desc">
                  {hasItems
                    ? emptyDescription
                    : 'Cuando el portal cargue tus secciones y estudiantes, aparecerán aquí.'}
                </p>
              </div>
            ) : (
              sections.map((section) => (
                <div
                  key={section.sectionId}
                  className="teacher-command-group"
                  role="group"
                  aria-labelledby={section.sectionId}
                >
                  <div className="teacher-command-group__head" id={section.sectionId}>
                    <span className="teacher-command-group__label">{section.group}</span>
                    <span className="teacher-command-group__count" aria-hidden="true">
                      {section.entries.length}
                    </span>
                  </div>

                  {section.entries.map((entry) => {
                    const isActive = entry.flatIndex === resolvedIndex;
                    return (
                      <div
                        key={entry.optionId}
                        id={entry.optionId}
                        ref={(element) => {
                          optionRefs.current[entry.flatIndex] = element;
                        }}
                        className="teacher-command-option"
                        role="option"
                        aria-selected={isActive}
                        data-index={entry.flatIndex}
                        onMouseDown={(event) => event.preventDefault()}
                        onMouseEnter={() => setActiveIndex(entry.flatIndex)}
                        onClick={() => handleSelect(entry.item)}
                      >
                        <span className="teacher-command-option__icon" aria-hidden="true">
                          {entry.item.icon ?? <Command size={16} />}
                        </span>
                        <span className="teacher-command-option__copy">
                          <span className="teacher-command-option__label">{entry.item.label}</span>
                          {entry.item.description && (
                            <span className="teacher-command-option__desc">
                              {entry.item.description}
                            </span>
                          )}
                        </span>
                        {entry.item.badge && (
                          <span className="teacher-command-option__badge">{entry.item.badge}</span>
                        )}
                      </div>
                    );
                  })}
                </div>
              ))
            )}
          </div>

          <p className="teacher-command-sr-only" role="status" aria-live="polite">
            {statusText}
          </p>
        </div>

        <footer className="teacher-command-footer">
          <span className="teacher-command-footer__count">
            {loading
              ? 'Cargando…'
              : flat.length === 0
                ? 'Sin resultados'
                : `${flat.length} ${flat.length === 1 ? 'resultado' : 'resultados'}`}
          </span>
          <span className="teacher-command-footer__hints" aria-hidden="true">
            <span className="teacher-command-hint">
              <kbd>↑</kbd>
              <kbd>↓</kbd>
              <span className="teacher-command-hint__label">navegar</span>
            </span>
            <span className="teacher-command-hint">
              <kbd>↵</kbd>
              <span className="teacher-command-hint__label">abrir</span>
            </span>
            <span className="teacher-command-hint">
              <kbd>esc</kbd>
              <span className="teacher-command-hint__label">cerrar</span>
            </span>
          </span>
        </footer>
      </div>
    </div>,
    document.body,
  );
}

/* =========================================================================
   API pública
   ========================================================================= */

export function TeacherCommandPalette({ open, ...props }: TeacherCommandPaletteProps) {
  if (!open || typeof document === 'undefined') return null;
  return <TeacherCommandPaletteDialog {...props} />;
}
