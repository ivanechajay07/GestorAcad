import React, { useEffect, useId, useMemo, useRef, useState } from 'react';
import type { KeyboardEvent } from 'react';
import {
  AlertCircle,
  ArrowLeftRight,
  BookOpenCheck,
  CheckCircle2,
  ChevronRight,
  ClipboardList,
  Download,
  Eye,
  EyeOff,
  FileSpreadsheet,
  Lock,
  MessageSquare,
  MinusCircle,
  PencilLine,
  Save,
  Search,
  Users,
} from 'lucide-react';
import { Badge } from '../ui/Badge';
import { Button } from '../ui/Button';
import { EmptyState } from '../ui/EmptyState';
import './GradebookPanel.css';

/* =========================================================================
   Tipos públicos
   ========================================================================= */

export interface GradebookEvaluation {
  id: number;
  name: string;
  type: string;
  weight: number;
  maxScore: number;
  published: boolean;
  date?: string | null;
}

export interface GradebookCell {
  score: number | null;
  observation?: string | null;
}

export interface GradebookRow {
  studentId: number;
  studentCode: string;
  studentName: string;
  email?: string | null;
  cells: Record<string, GradebookCell>;
  average: number | null;
  approved: boolean | null;
  gradedCount: number;
}

export interface GradebookPanelProps {
  evaluations: GradebookEvaluation[];
  rows: GradebookRow[];
  minimumGrade?: number;
  loading?: boolean;
  readOnly?: boolean;
  dirty?: boolean;
  saving?: boolean;
  savedAt?: string | null;
  query?: string;
  onQueryChange?: (value: string) => void;
  onScoreChange: (studentId: number, evaluationId: number, score: number | null) => void;
  onSave: () => void;
  onExportCsv: () => void;
  onExportXlsx?: () => void;
  exportingXlsx?: boolean;
  onOpenStudent?: (studentId: number) => void;
  onRequestChange?: (studentId: number, evaluationId: number) => void;
  className?: string;
}

type Tone = 'success' | 'danger' | 'pending';

/* =========================================================================
   Utilidades de presentación
   ========================================================================= */

const numberFormatter = new Intl.NumberFormat('es', { maximumFractionDigits: 2 });
const shortDateFormatter = new Intl.DateTimeFormat('es', { day: '2-digit', month: 'short' });

const cellKey = (studentId: number, evaluationId: number) => `${studentId}:${evaluationId}`;

const formatNumber = (value: number | null | undefined) => (
  value === null || value === undefined || Number.isNaN(value) ? '—' : numberFormatter.format(value)
);

const formatShortDate = (value?: string | null) => {
  if (!value) return null;
  // Evita el desfase de zona horaria cuando la API entrega una fecha ISO sin hora.
  const dateOnly = /^(\d{4})-(\d{2})-(\d{2})/.exec(value);
  const parsed = dateOnly
    ? new Date(Number(dateOnly[1]), Number(dateOnly[2]) - 1, Number(dateOnly[3]))
    : new Date(value);
  if (Number.isNaN(parsed.getTime())) return value;
  return shortDateFormatter.format(parsed);
};

const normalizeText = (value: string) => (
  value.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLocaleLowerCase().trim()
);

const getInitials = (name: string) => {
  const parts = name.trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return '?';
  if (parts.length === 1) return parts[0].slice(0, 2).toLocaleUpperCase();
  return `${parts[0][0]}${parts[parts.length - 1][0]}`.toLocaleUpperCase();
};

/**
 * Convierte el texto de un input numérico en una nota válida.
 * Devuelve `undefined` cuando el texto no representa un número.
 */
const clampScore = (raw: string, maxScore: number): number | null | undefined => {
  const trimmed = raw.trim();
  if (trimmed === '') return null;
  const parsed = Number(trimmed.replace(',', '.'));
  if (!Number.isFinite(parsed)) return undefined;
  return Math.min(Math.max(parsed, 0), maxScore);
};

const resolveApproval = (row: GradebookRow, minimumGrade: number): boolean | null => {
  if (typeof row.approved === 'boolean') return row.approved;
  if (typeof row.average !== 'number') return null;
  return row.average >= minimumGrade;
};

const toneLabel: Record<Tone, string> = {
  success: 'Aprobado',
  danger: 'Desaprobado',
  pending: 'Pendiente',
};

/* =========================================================================
   Componente presentacional
   Controlado por props: no hace fetch ni calcula reglas de negocio.
   ========================================================================= */

export const GradebookPanel: React.FC<GradebookPanelProps> = ({
  evaluations,
  rows,
  minimumGrade = 11,
  loading = false,
  readOnly = false,
  dirty,
  saving = false,
  savedAt = null,
  query = '',
  onQueryChange,
  onScoreChange,
  onSave,
  onExportCsv,
  onExportXlsx,
  exportingXlsx = false,
  onOpenStudent,
  onRequestChange,
  className = '',
}) => {
  const titleId = useId();
  const keyboardHintId = useId();
  const tableRef = useRef<HTMLTableElement>(null);
  const scrollRef = useRef<HTMLDivElement>(null);
  const [drafts, setDrafts] = useState<Record<string, string>>({});
  const [hasHorizontalOverflow, setHasHorizontalOverflow] = useState(false);

  // La pista de desplazamiento solo aparece cuando la tabla realmente desborda.
  useEffect(() => {
    const container = scrollRef.current;
    if (!container || typeof ResizeObserver === 'undefined') return;

    const measure = () => {
      const table = tableRef.current;
      if (!table) return;
      setHasHorizontalOverflow(table.getBoundingClientRect().width > container.clientWidth + 2);
    };

    measure();
    const observer = new ResizeObserver(measure);
    observer.observe(container);
    if (tableRef.current) observer.observe(tableRef.current);
    return () => observer.disconnect();
  }, [evaluations.length, rows.length, query, loading, readOnly]);

  const hasQuery = query.trim().length > 0;

  const visibleRows = useMemo(() => {
    if (!hasQuery) return rows;
    const needle = normalizeText(query);
    return rows.filter((row) => (
      normalizeText(row.studentName).includes(needle)
      || normalizeText(row.studentCode).includes(needle)
      || normalizeText(row.email ?? '').includes(needle)
    ));
  }, [hasQuery, query, rows]);

  const totalWeight = useMemo(
    () => evaluations.reduce((total, evaluation) => (
      Number.isFinite(evaluation.weight) ? total + evaluation.weight : total
    ), 0),
    [evaluations],
  );

  const canSave = !readOnly && !loading && !saving && dirty !== false;
  const canExport = !loading && evaluations.length > 0 && rows.length > 0;

  const statusChip = saving ? (
    <Badge variant="info" size="sm">Guardando…</Badge>
  ) : loading ? (
    <Badge variant="info" size="sm">Cargando…</Badge>
  ) : dirty ? (
    <Badge variant="warning" size="sm" dot>Sin guardar</Badge>
  ) : savedAt ? (
    <Badge variant="success" size="sm" dot>Guardado · {savedAt}</Badge>
  ) : readOnly ? (
    <Badge variant="outline" size="sm">Solo lectura</Badge>
  ) : (
    <Badge variant="outline" size="sm">Sin cambios</Badge>
  );

  /* --- Edición de notas -------------------------------------------------- */

  const updateScore = (
    studentId: number,
    evaluation: GradebookEvaluation,
    raw: string,
  ) => {
    const next = clampScore(raw, evaluation.maxScore);
    if (next !== undefined) onScoreChange(studentId, evaluation.id, next);
  };

  const handleScoreChange = (
    studentId: number,
    evaluation: GradebookEvaluation,
    raw: string,
  ) => {
    setDrafts((previous) => ({
      ...previous,
      [cellKey(studentId, evaluation.id)]: raw,
    }));
    updateScore(studentId, evaluation, raw);
  };

  const handleScoreFocus = (
    studentId: number,
    evaluation: GradebookEvaluation,
    currentScore: number | null,
  ) => {
    const key = cellKey(studentId, evaluation.id);
    setDrafts((previous) => (
      previous[key] !== undefined
        ? previous
        : { ...previous, [key]: currentScore === null ? '' : String(currentScore) }
    ));
  };

  const clearDraft = (key: string) => {
    setDrafts((previous) => {
      if (previous[key] === undefined) return previous;
      const next = { ...previous };
      delete next[key];
      return next;
    });
  };

  const handleScoreBlur = (
    studentId: number,
    evaluation: GradebookEvaluation,
    currentScore: number | null,
  ) => {
    const key = cellKey(studentId, evaluation.id);
    const draft = drafts[key];
    if (draft !== undefined) {
      const next = clampScore(draft, evaluation.maxScore);
      if (next !== undefined && next !== currentScore) {
        onScoreChange(studentId, evaluation.id, next);
      }
      clearDraft(key);
    }
  };

  const moveFocus = (
    current: HTMLInputElement,
    evaluationId: number,
    direction: 1 | -1,
  ) => {
    const table = tableRef.current;
    if (!table) return;
    const inputs = Array.from(
      table.querySelectorAll<HTMLInputElement>(
        `input[data-gradebook-eval="${evaluationId}"]:not(:disabled)`,
      ),
    );
    const target = inputs[inputs.indexOf(current) + direction];
    if (target) {
      target.focus();
      target.select();
    }
  };

  const moveFocusInRow = (current: HTMLInputElement, direction: 1 | -1) => {
    const row = current.closest('tr');
    if (!row) return;
    const inputs = Array.from(
      row.querySelectorAll<HTMLInputElement>('input[data-gradebook-eval]:not(:disabled)'),
    );
    const target = inputs[inputs.indexOf(current) + direction];
    if (target) {
      target.focus();
      target.select();
    }
  };

  const handleScoreKeyDown = (
    event: KeyboardEvent<HTMLInputElement>,
    evaluationId: number,
  ) => {
    if (event.key === 'Escape') {
      event.currentTarget.blur();
      return;
    }

    const isEnter = event.key === 'Enter';
    const isVerticalArrow = event.altKey
      && (event.key === 'ArrowDown' || event.key === 'ArrowUp');
    const isHorizontalArrow = event.altKey
      && (event.key === 'ArrowLeft' || event.key === 'ArrowRight');

    if (!isEnter && !isVerticalArrow && !isHorizontalArrow) return;
    event.preventDefault();

    if (isHorizontalArrow) {
      moveFocusInRow(event.currentTarget, event.key === 'ArrowLeft' ? -1 : 1);
      return;
    }

    const direction: 1 | -1 = event.key === 'ArrowUp' || (isEnter && event.shiftKey) ? -1 : 1;
    moveFocus(event.currentTarget, evaluationId, direction);
  };

  /* --- Skeleton ---------------------------------------------------------- */

  const skeletonEvalColumns = evaluations.length > 0 ? Math.min(evaluations.length, 4) : 3;
  const skeletonColumns = `minmax(0, 1.6fr) repeat(${skeletonEvalColumns}, minmax(0, 1fr)) minmax(0, 0.8fr) minmax(0, 0.9fr)`;

  /* --- Render ------------------------------------------------------------ */

  return (
    <section
      className={`gradebook ${className}`.trim()}
      aria-labelledby={titleId}
      aria-busy={loading || saving || undefined}
    >
      <div className="gradebook-head">
        <div className="gradebook-head__identity">
          <span className="gradebook-head__icon" aria-hidden="true">
            <BookOpenCheck size={19} />
          </span>
          <div className="gradebook-head__copy">
            <span className="gradebook-head__eyebrow">Calificación</span>
            <h2 className="gradebook-head__title" id={titleId}>Libro de notas consolidado</h2>
            <p className="gradebook-head__desc">
              Revisa, edita y publica las calificaciones de la sección en una sola vista.
            </p>
          </div>
        </div>

        <div className="gradebook-head__actions">
          <span className="gradebook-status-chip" role="status" aria-live="polite">
            {statusChip}
          </span>
          <Button
            size="sm"
            variant="primary"
            leftIcon={<Save size={14} />}
            onClick={onSave}
            isLoading={saving}
            disabled={!canSave}
            title={readOnly ? 'El acta está cerrada' : 'Guardar cambios (Ctrl+S)'}
            aria-keyshortcuts="Control+S Meta+S"
          >
            {saving ? 'Guardando…' : 'Guardar'}
          </Button>
          <Button
            size="sm"
            variant="secondary"
            leftIcon={<Download size={14} />}
            onClick={onExportCsv}
            disabled={!canExport}
          >
            Exportar CSV
          </Button>
          {onExportXlsx && (
            <Button
              size="sm"
              variant="secondary"
              leftIcon={<FileSpreadsheet size={14} />}
              onClick={onExportXlsx}
              isLoading={exportingXlsx}
              disabled={!canExport || exportingXlsx}
            >
              Excel
            </Button>
          )}
        </div>
      </div>

      <ul className="gradebook-legend" aria-label="Leyenda del libro de notas">
        <li className="gradebook-legend__item is-success">
          <Eye size={13} aria-hidden="true" />
          <span>Evaluación publicada</span>
        </li>
        <li className="gradebook-legend__item is-warning">
          <EyeOff size={13} aria-hidden="true" />
          <span>Evaluación oculta</span>
        </li>
        <li className="gradebook-legend__item is-success">
          <CheckCircle2 size={13} aria-hidden="true" />
          <span>Aprobado</span>
        </li>
        <li className="gradebook-legend__item is-danger">
          <AlertCircle size={13} aria-hidden="true" />
          <span>Desaprobado</span>
        </li>
        <li className="gradebook-legend__item is-pending">
          <MinusCircle size={13} aria-hidden="true" />
          <span>Pendiente</span>
        </li>
        <li className="gradebook-legend__threshold">
          Mínimo aprobatorio: <strong>{formatNumber(minimumGrade)}</strong>
        </li>
      </ul>

      {readOnly && !loading && (
        <p className="gradebook-callout" role="note">
          <Lock size={15} aria-hidden="true" />
          <span>
            <strong>Acta cerrada.</strong> El libro de notas está en solo lectura y las notas
            no se pueden editar.
            {onRequestChange && ' Usa el botón de lápiz de cada celda para solicitar un cambio.'}
          </span>
        </p>
      )}

      {!loading && rows.length > 0 && evaluations.length > 0 && (
        <div className="gradebook-toolbar">
          {onQueryChange && (
            <>
              <div className="search-box gradebook-search">
                <Search size={15} color="var(--text-muted)" aria-hidden="true" />
                <input
                  type="search"
                  value={query}
                  onChange={(event) => onQueryChange(event.target.value)}
                  placeholder="Buscar por nombre, código o correo…"
                  aria-label="Buscar estudiante en el libro de notas"
                />
              </div>
              {hasQuery && (
                <Button size="sm" variant="ghost" onClick={() => onQueryChange('')}>
                  Limpiar
                </Button>
              )}
            </>
          )}

          <p className="gradebook-toolbar__meta">
            <span>
              {hasQuery
                ? `${visibleRows.length} de ${rows.length} estudiantes`
                : `${rows.length} ${rows.length === 1 ? 'estudiante' : 'estudiantes'}`}
            </span>
            <span aria-hidden="true">·</span>
            <span>{evaluations.length} {evaluations.length === 1 ? 'evaluación' : 'evaluaciones'}</span>
            <span aria-hidden="true">·</span>
            <span>Peso evaluado {formatNumber(totalWeight)}%</span>
          </p>
        </div>
      )}

      {!readOnly && (
        <p className="sr-only" id={keyboardHintId}>
          Enter baja de fila; Mayús+Enter sube; Alt+flecha arriba o abajo mueve entre filas; Alt+flecha izquierda o derecha mueve entre evaluaciones.
        </p>
      )}

      {loading ? (
        <div className="gradebook-loading">
          <p className="sr-only" role="status" aria-live="polite">Cargando libro de notas…</p>
          <div className="gradebook-skeleton" aria-hidden="true">
            {Array.from({ length: 6 }).map((_, rowIndex) => (
              <div
                key={rowIndex}
                className={`gradebook-skeleton__row${rowIndex === 0 ? ' is-head' : ''}`}
                style={{ gridTemplateColumns: skeletonColumns }}
              >
                {Array.from({ length: skeletonEvalColumns + 3 }).map((__, columnIndex) => (
                  <span
                    key={columnIndex}
                    className={`gradebook-skeleton__${rowIndex === 0 ? 'bar' : columnIndex === 0 ? 'bar is-name' : 'cell'}`}
                  />
                ))}
              </div>
            ))}
          </div>
        </div>
      ) : evaluations.length === 0 ? (
        <div className="gradebook-empty">
          <EmptyState
            compact
            icon={<ClipboardList size={22} />}
            title="Sin evaluaciones configuradas"
            description="Crea al menos una evaluación para comenzar a registrar las notas de la sección."
          />
        </div>
      ) : rows.length === 0 ? (
        <div className="gradebook-empty">
          <EmptyState
            compact
            icon={<Users size={22} />}
            title="Sin estudiantes en la sección"
            description="Cuando la sección tenga estudiantes matriculados, sus notas aparecerán aquí."
          />
        </div>
      ) : visibleRows.length === 0 ? (
        <div className="gradebook-empty">
          <EmptyState
            compact
            icon={<Search size={22} />}
            title="Sin coincidencias"
            description="Prueba con otro nombre, código o correo de estudiante."
            action={onQueryChange ? (
              <Button size="sm" variant="ghost" onClick={() => onQueryChange('')}>
                Limpiar búsqueda
              </Button>
            ) : undefined}
          />
        </div>
      ) : (
        <>
          {hasHorizontalOverflow && (
            <p className="gradebook-scroll-hint">
              <ArrowLeftRight size={13} aria-hidden="true" />
              Desliza horizontalmente para ver todas las evaluaciones.
            </p>
          )}

          <div
            className="gradebook-scroll"
            ref={scrollRef}
            role="region"
            aria-label="Tabla del libro de notas"
            tabIndex={0}
          >
            <table className="gradebook-table" ref={tableRef}>
              <caption className="sr-only">
                Libro de notas consolidado: {rows.length} estudiantes y {evaluations.length} evaluaciones.
              </caption>
              <thead>
                <tr>
                  <th scope="col" className="gradebook-student-head">
                    Estudiante
                    <small>{rows.length} en total</small>
                  </th>

                  {evaluations.map((evaluation) => {
                    const dateLabel = formatShortDate(evaluation.date);
                    return (
                      <th
                        scope="col"
                        key={evaluation.id}
                        className={`gradebook-eval${evaluation.published ? '' : ' is-hidden-eval'}`}
                      >
                        <span className="gradebook-eval__name" title={evaluation.name}>
                          {evaluation.name}
                        </span>
                        <span className="gradebook-eval__meta">
                          <span className="gradebook-eval__type" title={evaluation.type}>
                            {evaluation.type}
                          </span>
                          <span aria-hidden="true">·</span>
                          <span className="gradebook-eval__weight">{formatNumber(evaluation.weight)}%</span>
                        </span>
                        <span className="gradebook-eval__foot">
                          <span className={`gradebook-eval__state ${evaluation.published ? 'is-visible' : 'is-hidden'}`}>
                            {evaluation.published
                              ? <Eye size={11} aria-hidden="true" />
                              : <EyeOff size={11} aria-hidden="true" />}
                            {evaluation.published ? 'Publicada' : 'Oculta'}
                          </span>
                          {dateLabel && (
                            <span className="gradebook-eval__date">{dateLabel}</span>
                          )}
                        </span>
                      </th>
                    );
                  })}

                  <th scope="col" className="gradebook-average-head">
                    Promedio
                    <small>Mín. {formatNumber(minimumGrade)}</small>
                  </th>
                  <th scope="col" className="gradebook-status-head">Estado</th>
                </tr>
              </thead>

              <tbody>
                {visibleRows.map((row) => {
                  const approved = resolveApproval(row, minimumGrade);
                  const tone: Tone = approved === null ? 'pending' : approved ? 'success' : 'danger';

                  return (
                    <tr key={row.studentId} className="gradebook-row">
                      <th scope="row" className="gradebook-student">
                        {onOpenStudent ? (
                          <button
                            type="button"
                            className="gradebook-student__button"
                            onClick={() => onOpenStudent(row.studentId)}
                            title={row.email ?? undefined}
                          >
                            <span className="sr-only">Abrir ficha del estudiante. </span>
                            <span className="gradebook-student__avatar" aria-hidden="true">
                              {getInitials(row.studentName)}
                            </span>
                            <span className="gradebook-student__copy">
                              <span className="gradebook-student__name">{row.studentName}</span>
                              <span className="gradebook-student__meta">
                                <span className="gradebook-student__code">{row.studentCode}</span>
                                <span aria-hidden="true">·</span>
                                <span title={`${row.gradedCount} de ${evaluations.length} evaluaciones calificadas`}>
                                  {row.gradedCount}/{evaluations.length}
                                </span>
                              </span>
                            </span>
                            <ChevronRight
                              size={14}
                              className="gradebook-student__chevron"
                              aria-hidden="true"
                            />
                          </button>
                        ) : (
                          <span className="gradebook-student__content" title={row.email ?? undefined}>
                            <span className="gradebook-student__avatar" aria-hidden="true">
                              {getInitials(row.studentName)}
                            </span>
                            <span className="gradebook-student__copy">
                              <span className="gradebook-student__name">{row.studentName}</span>
                              <span className="gradebook-student__meta">
                                <span className="gradebook-student__code">{row.studentCode}</span>
                                <span aria-hidden="true">·</span>
                                <span title={`${row.gradedCount} de ${evaluations.length} evaluaciones calificadas`}>
                                  {row.gradedCount}/{evaluations.length}
                                </span>
                              </span>
                            </span>
                          </span>
                        )}
                      </th>

                      {evaluations.map((evaluation) => {
                        const cell = row.cells[String(evaluation.id)];
                        const score = cell?.score ?? null;
                        const observation = cell?.observation?.trim() ?? '';
                        const key = cellKey(row.studentId, evaluation.id);
                        const draft = readOnly ? undefined : drafts[key];
                        const inputValue = draft !== undefined
                          ? draft
                          : score === null ? '' : String(score);
                        const showNote = Boolean(observation) && !(readOnly && onRequestChange);
                        const inputTitle = [
                          observation ? `Observación: ${observation}` : null,
                          evaluation.published ? null : 'Esta evaluación no está publicada a los estudiantes.',
                        ].filter(Boolean).join(' ');

                        return (
                          <td
                            key={evaluation.id}
                            className={`gradebook-cell${evaluation.published ? '' : ' is-hidden-eval'}`}
                          >
                            <div className="gradebook-score">
                              <input
                                className={`gradebook-input${evaluation.published ? '' : ' is-hidden-eval'}`}
                                type="number"
                                inputMode="decimal"
                                min={0}
                                max={evaluation.maxScore}
                                step={0.01}
                                value={inputValue}
                                placeholder="—"
                                disabled={readOnly}
                                aria-label={`Nota de ${row.studentName} en ${evaluation.name}${evaluation.published ? '' : ' (evaluación no publicada)'}. Escala de 0 a ${formatNumber(evaluation.maxScore)}.`}
                                aria-describedby={readOnly ? undefined : keyboardHintId}
                                aria-keyshortcuts={readOnly ? undefined : 'Enter Shift+Enter Alt+ArrowDown Alt+ArrowUp Alt+ArrowLeft Alt+ArrowRight'}
                                data-gradebook-eval={evaluation.id}
                                title={inputTitle || undefined}
                                onChange={(event) => handleScoreChange(row.studentId, evaluation, event.target.value)}
                                onFocus={() => handleScoreFocus(row.studentId, evaluation, score)}
                                onBlur={() => handleScoreBlur(row.studentId, evaluation, score)}
                                onKeyDown={(event) => handleScoreKeyDown(event, evaluation.id)}
                              />
                              {showNote && (
                                <span className="gradebook-note" title={`Observación: ${observation}`}>
                                  <MessageSquare size={12} aria-hidden="true" />
                                  <span className="sr-only">Observación: {observation}</span>
                                </span>
                              )}
                              {readOnly && onRequestChange && (
                                <button
                                  type="button"
                                  className="gradebook-request"
                                  onClick={() => onRequestChange(row.studentId, evaluation.id)}
                                  aria-label={`Solicitar cambio de nota de ${row.studentName} en ${evaluation.name}`}
                                  title="Solicitar cambio de nota"
                                >
                                  <PencilLine size={13} aria-hidden="true" />
                                </button>
                              )}
                            </div>
                          </td>
                        );
                      })}

                      <td className={`gradebook-average is-${tone}`}>
                        <span className="sr-only">Promedio: </span>
                        <span className="gradebook-average__value">{formatNumber(row.average)}</span>
                        <span className="sr-only">. {toneLabel[tone]}.</span>
                      </td>

                      <td className="gradebook-status-cell">
                        <span className={`gradebook-status is-${tone}`}>
                          {tone === 'success' && <CheckCircle2 size={13} aria-hidden="true" />}
                          {tone === 'danger' && <AlertCircle size={13} aria-hidden="true" />}
                          {tone === 'pending' && <MinusCircle size={13} aria-hidden="true" />}
                          {toneLabel[tone]}
                        </span>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </>
      )}
    </section>
  );
};

export default GradebookPanel;
