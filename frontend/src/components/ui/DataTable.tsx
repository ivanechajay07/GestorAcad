import React from 'react';
import { ArrowDown, ArrowUp, ArrowUpDown, X } from 'lucide-react';
import { EmptyState } from './EmptyState';

export type SortDirection = 'asc' | 'desc';

export interface DataTableSort {
  key: string;
  direction: SortDirection;
}

export interface ActiveFilterChip {
  key: string;
  label: string;
  value?: string;
  onRemove: () => void;
}

export interface DataTableColumn<T> {
  key: string;
  label?: React.ReactNode;
  header?: React.ReactNode;
  width?: string;
  align?: 'left' | 'center' | 'right';
  sortable?: boolean;
  sortBy?: string;
  sortKey?: string;
  className?: string;
  cellClassName?: string;
  render: (row: T) => React.ReactNode;
}

export interface DataTableProps<T> {
  rows: T[];
  columns: DataTableColumn<T>[];
  rowKey: (row: T) => string | number;
  tableClassName?: string;
  sort?: DataTableSort | null;
  onSortChange?: ((next: DataTableSort | null) => void) | React.Dispatch<React.SetStateAction<DataTableSort>>;
  selectable?: boolean;
  selectedKeys?: Set<string | number>;
  onToggleRow?: (key: string | number) => void;
  onToggleAll?: (checked: boolean) => void;
  bulkActions?: React.ReactNode;
  onClearSelection?: () => void;
  onRowClick?: (row: T) => void;
  activeRowKey?: string | number | null;
  activeFilters?: ActiveFilterChip[];
  onClearAllFilters?: () => void;
  loading?: boolean;
  skeletonRows?: number;
  emptyIcon?: React.ReactNode;
  emptyTitle?: string;
  emptyDescription?: string;
  emptyAction?: React.ReactNode;
  scrollHint?: string;
  /** Etiqueta accesible del contenedor con desplazamiento horizontal. */
  tableLabel?: string;
}

const INTERACTIVE_SELECTOR =
  'button, a, input, select, textarea, label, [role="button"], [role="menu"], [role="menuitem"], [contenteditable="true"]';

/**
 * Un clic sobre cualquier control de la fila (incluidos los iconos SVG que
 * viven dentro de un botón) no debe disparar también la acción de la fila.
 * Se usa `Element` en vez de `HTMLElement` porque los `<svg>` no heredan de
 * `HTMLElement` y antes se colaban como clic de fila.
 */
const isInteractiveTarget = (target: EventTarget | null): boolean => {
  if (!(target instanceof Element)) return false;
  return Boolean(target.closest(INTERACTIVE_SELECTOR));
};

/**
 * Tabla interactiva reutilizable con ordenamiento por columnas, selección en lote,
 * chips de filtros activos, skeleton de carga y apertura de detalle por fila.
 */
export function DataTable<T>({
  rows,
  columns,
  rowKey,
  tableClassName = '',
  sort = null,
  onSortChange,
  selectable = false,
  selectedKeys,
  onToggleRow,
  onToggleAll,
  bulkActions,
  onClearSelection,
  onRowClick,
  activeRowKey = null,
  activeFilters = [],
  onClearAllFilters,
  loading = false,
  skeletonRows = 6,
  emptyIcon,
  emptyTitle = 'Sin registros para mostrar',
  emptyDescription = 'Ajusta los filtros o crea un nuevo registro.',
  emptyAction,
  scrollHint = 'Desliza para ver más columnas →',
  tableLabel = 'Tabla de datos',
}: DataTableProps<T>): React.ReactElement {
  const visibleRowKeys = rows.map(rowKey);
  const selectedCount = selectedKeys ? visibleRowKeys.filter((k) => selectedKeys.has(k)).length : 0;
  const totalSelected = selectedKeys?.size ?? 0;
  const allVisibleSelected = rows.length > 0 && selectedCount === rows.length;
  const someVisibleSelected = selectedCount > 0 && selectedCount < rows.length;

  const handleSort = (column: DataTableColumn<T>) => {
    if (!column.sortable || !onSortChange) return;
    const key = column.sortBy ?? column.sortKey ?? column.key;
    const applySort = (next: DataTableSort | null) => {
      (onSortChange as (value: DataTableSort | null) => void)(next);
    };
    if (!sort || sort.key !== key) {
      applySort({ key, direction: 'asc' });
      return;
    }
    if (sort.direction === 'asc') {
      applySort({ key, direction: 'desc' });
      return;
    }
    applySort(null);
  };

  const totalColumns = columns.length + (selectable ? 1 : 0);

  return (
    <div className="interactive-table">
      {(activeFilters.length > 0 || (selectable && totalSelected > 0)) && (
        <div className="interactive-table__bars">
          {activeFilters.length > 0 && (
            <div className="filter-chips" aria-label="Filtros activos">
              {activeFilters.map((chip) => (
                <button
                  key={chip.key}
                  type="button"
                  className="filter-chip"
                  onClick={chip.onRemove}
                  aria-label={`Quitar filtro ${chip.label}: ${chip.value}`}
                >
                  <span className="filter-chip__label">{chip.label}:</span>
                  <strong>{chip.value}</strong>
                  <X size={12} aria-hidden="true" />
                </button>
              ))}
              {onClearAllFilters && (
                <button type="button" className="filter-chips__clear" onClick={onClearAllFilters}>
                  Limpiar filtros
                </button>
              )}
            </div>
          )}

          {selectable && totalSelected > 0 && (
            <div className="bulk-action-bar" role="region" aria-label="Acciones en lote">
              <span className="bulk-action-bar__count">
                <strong>{totalSelected}</strong> {totalSelected === 1 ? 'seleccionado' : 'seleccionados'}
              </span>
              <div className="bulk-action-bar__actions">
                {bulkActions}
                {onClearSelection && (
                  <button type="button" className="bulk-action-bar__clear" onClick={onClearSelection}>
                    Limpiar selección
                  </button>
                )}
              </div>
            </div>
          )}
        </div>
      )}

      <p className="table-scroll-hint">{scrollHint}</p>

      <div
        className="data-table-wrap"
        role="region"
        aria-label={tableLabel}
        tabIndex={0}
      >
        <table className={`data-table data-table--stack ${tableClassName}`.trim()}>
          <colgroup>
            {selectable && <col style={{ width: '44px' }} />}
            {columns.map((column) => (
              <col key={column.key} style={column.width ? { width: column.width } : undefined} />
            ))}
          </colgroup>

          <thead>
            <tr>
              {selectable && (
                <th className="table-check-col" scope="col">
                  <input
                    type="checkbox"
                    className="table-checkbox"
                    aria-label="Seleccionar todos los registros visibles"
                    checked={allVisibleSelected}
                    ref={(node) => {
                      if (node) node.indeterminate = someVisibleSelected;
                    }}
                    onChange={(event) => onToggleAll?.(event.target.checked)}
                  />
                </th>
              )}

              {columns.map((column) => {
                const key = column.sortBy ?? column.key;
                const isSorted = sort?.key === key;
                const ariaSort = column.sortable
                  ? isSorted
                    ? sort.direction === 'asc'
                      ? 'ascending'
                      : 'descending'
                    : 'none'
                  : undefined;

                return (
                  <th
                    key={column.key}
                    scope="col"
                    aria-sort={ariaSort}
                    style={column.align ? { textAlign: column.align } : undefined}
                  >
                    {column.sortable && onSortChange ? (
                      <button
                        type="button"
                        className={`table-sort-btn${isSorted ? ' is-sorted' : ''}`}
                        onClick={() => handleSort(column)}
                      >
                        <span>{column.label ?? column.header}</span>
                        {isSorted ? (
                          sort.direction === 'asc' ? (
                            <ArrowUp size={13} aria-hidden="true" />
                          ) : (
                            <ArrowDown size={13} aria-hidden="true" />
                          )
                        ) : (
                          <ArrowUpDown size={13} className="table-sort-btn__idle" aria-hidden="true" />
                        )}
                      </button>
                    ) : (
                      column.label ?? column.header
                    )}
                  </th>
                );
              })}
            </tr>
          </thead>

          <tbody>
            {loading ? (
              Array.from({ length: skeletonRows }, (_, rowIndex) => (
                <tr key={`skeleton-${rowIndex}`} className="table-skeleton-row" aria-hidden="true">
                  {selectable && (
                    <td>
                      <span className="skeleton-block table-skeleton-box" />
                    </td>
                  )}
                  {columns.map((column) => (
                    <td key={column.key}>
                      <span className="skeleton-block table-skeleton-bar" />
                    </td>
                  ))}
                </tr>
              ))
            ) : rows.length === 0 ? (
              <tr>
                <td colSpan={totalColumns}>
                  <EmptyState
                    compact
                    icon={emptyIcon}
                    title={emptyTitle}
                    description={emptyDescription}
                    action={emptyAction}
                  />
                </td>
              </tr>
            ) : (
              rows.map((row) => {
                const key = rowKey(row);
                const isSelected = Boolean(selectedKeys?.has(key));
                const isActive = activeRowKey != null && activeRowKey === key;

                return (
                  <tr
                    key={key}
                    className={[
                      onRowClick ? 'is-clickable' : '',
                      isSelected ? 'is-selected' : '',
                      isActive ? 'is-active-row' : '',
                    ]
                      .filter(Boolean)
                      .join(' ')}
                    onClick={
                      onRowClick
                        ? (event) => {
                            if (isInteractiveTarget(event.target)) return;
                            onRowClick(row);
                          }
                        : undefined
                    }
                  >
                    {selectable && (
                      <td className="table-check-col" data-label="Seleccionar">
                        <input
                          type="checkbox"
                          className="table-checkbox"
                          aria-label={`Seleccionar fila ${key}`}
                          checked={isSelected}
                          onChange={() => onToggleRow?.(key)}
                        />
                      </td>
                    )}

                    {columns.map((column) => (
                      <td
                        key={column.key}
                        className={column.cellClassName}
                        style={column.align ? { textAlign: column.align } : undefined}
                      >
                        {column.render(row)}
                      </td>
                    ))}
                  </tr>
                );
              })
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}
