import { act } from 'react';
import { createRoot, type Root } from 'react-dom/client';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { DataTable, type DataTableSort } from './DataTable';

(globalThis as { IS_REACT_ACT_ENVIRONMENT?: boolean }).IS_REACT_ACT_ENVIRONMENT = true;

interface Row {
  id: number;
  name: string;
}

const SAMPLE_ROWS: Row[] = [
  { id: 1, name: 'Ana' },
  { id: 2, name: 'Luis' },
];

let container: HTMLDivElement;
let root: Root;

beforeEach(() => {
  container = document.createElement('div');
  document.body.appendChild(container);
  root = createRoot(container);
});

afterEach(() => {
  act(() => root.unmount());
  container.remove();
});

describe('DataTable', () => {
  it('alterna el ordenamiento ascendente, descendente y sin orden', () => {
    const onSortChange = vi.fn();
    const renderWithSort = (sort: DataTableSort | null) => {
      act(() =>
        root.render(
          <DataTable<Row>
            rows={SAMPLE_ROWS}
            rowKey={(r) => r.id}
            sort={sort}
            onSortChange={onSortChange}
            columns={[
              { key: 'name', label: 'Nombre', sortable: true, render: (r) => r.name },
            ]}
          />
        )
      );
    };

    renderWithSort(null);
    const sortBtn = () => container.querySelector<HTMLButtonElement>('.table-sort-btn')!;
    expect(container.querySelector('th')?.getAttribute('aria-sort')).toBe('none');

    act(() => sortBtn().click());
    expect(onSortChange).toHaveBeenLastCalledWith({ key: 'name', direction: 'asc' });

    renderWithSort({ key: 'name', direction: 'asc' });
    expect(container.querySelector('th')?.getAttribute('aria-sort')).toBe('ascending');
    act(() => sortBtn().click());
    expect(onSortChange).toHaveBeenLastCalledWith({ key: 'name', direction: 'desc' });

    renderWithSort({ key: 'name', direction: 'desc' });
    expect(container.querySelector('th')?.getAttribute('aria-sort')).toBe('descending');
    act(() => sortBtn().click());
    expect(onSortChange).toHaveBeenLastCalledWith(null);
  });

  it('muestra chips de filtros activos y barra de selección en lote', () => {
    const onRemoveFilter = vi.fn();
    const onClearAll = vi.fn();
    const onToggleRow = vi.fn();
    const onClearSelection = vi.fn();

    act(() =>
      root.render(
        <DataTable<Row>
          rows={SAMPLE_ROWS}
          rowKey={(r) => r.id}
          selectable
          selectedKeys={new Set([1])}
          onToggleRow={onToggleRow}
          onClearSelection={onClearSelection}
          bulkActions={<button type="button">Acción masiva</button>}
          activeFilters={[{ key: 'q', label: 'Búsqueda', value: 'Ana', onRemove: onRemoveFilter }]}
          onClearAllFilters={onClearAll}
          columns={[{ key: 'name', label: 'Nombre', render: (r) => r.name }]}
        />
      )
    );

    expect(container.querySelector('.filter-chip')?.textContent).toContain('Ana');
    expect(container.querySelector('.bulk-action-bar__count')?.textContent).toContain('1 seleccionado');

    act(() => {
      container.querySelector<HTMLButtonElement>('.filter-chip')?.click();
      container.querySelector<HTMLButtonElement>('.filter-chips__clear')?.click();
      container.querySelector<HTMLButtonElement>('.bulk-action-bar__clear')?.click();
    });

    expect(onRemoveFilter).toHaveBeenCalledTimes(1);
    expect(onClearAll).toHaveBeenCalledTimes(1);
    expect(onClearSelection).toHaveBeenCalledTimes(1);
  });

  it('dispara onRowClick solo en celdas no interactivas y soporta estado skeleton', () => {
    const onRowClick = vi.fn();
    const onButton = vi.fn();

    act(() =>
      root.render(
        <DataTable<Row>
          rows={SAMPLE_ROWS}
          rowKey={(r) => r.id}
          onRowClick={onRowClick}
          columns={[
            { key: 'name', label: 'Nombre', render: (r) => r.name },
            {
              key: 'actions',
              label: 'Acciones',
              render: () => (
                <button type="button" className="row-action" onClick={onButton}>
                  <svg aria-hidden="true" width="12" height="12" />
                  <span>Editar</span>
                </button>
              ),
            },
          ]}
        />
      )
    );

    const firstCell = container.querySelector<HTMLTableCellElement>('tbody tr td')!;
    act(() => firstCell.click());
    expect(onRowClick).toHaveBeenCalledWith(SAMPLE_ROWS[0]);

    const innerButton = container.querySelector<HTMLButtonElement>('.row-action')!;
    act(() => innerButton.click());
    expect(onButton).toHaveBeenCalledTimes(1);
    expect(onRowClick).toHaveBeenCalledTimes(1);

    // Un clic sobre el icono SVG de un botón tampoco debe abrir la fila.
    act(() => {
      container
        .querySelector('.row-action svg')!
        .dispatchEvent(new MouseEvent('click', { bubbles: true }));
    });
    expect(onButton).toHaveBeenCalledTimes(2);
    expect(onRowClick).toHaveBeenCalledTimes(1);

    // Lo mismo para cualquier descendiente del control interactivo.
    act(() => {
      container
        .querySelector('.row-action span')!
        .dispatchEvent(new MouseEvent('click', { bubbles: true }));
    });
    expect(onButton).toHaveBeenCalledTimes(3);
    expect(onRowClick).toHaveBeenCalledTimes(1);

    act(() =>
      root.render(
        <DataTable<Row>
          rows={[]}
          rowKey={(r) => r.id}
          loading
          skeletonRows={3}
          columns={[{ key: 'name', label: 'Nombre', render: (r) => r.name }]}
        />
      )
    );
    expect(container.querySelectorAll('.table-skeleton-row')).toHaveLength(3);
  });
});
