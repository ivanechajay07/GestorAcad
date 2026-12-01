import { act } from 'react';
import type { ComponentProps } from 'react';
import { createRoot, type Root } from 'react-dom/client';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { TeacherCommandPalette } from './TeacherCommandPalette';
import type { CommandPaletteItem } from './TeacherCommandPalette';

(globalThis as { IS_REACT_ACT_ENVIRONMENT?: boolean }).IS_REACT_ACT_ENVIRONMENT = true;

const items: CommandPaletteItem[] = [
  {
    id: 'section-1',
    label: 'Cálculo I · Sección A',
    description: 'Periodo 2026-II · 32 estudiantes',
    group: 'Secciones',
    keywords: 'mate matematica',
  },
  {
    id: 'student-1',
    label: 'Lucía Vega',
    description: 'Código 2026-0001 · lucia.vega@unintep.edu.pe',
    group: 'Estudiantes',
    keywords: 'alumna',
  },
  {
    id: 'action-save',
    label: 'Guardar libro de notas',
    description: 'Cambios pendientes',
    group: 'Acciones',
    keywords: 'grabar',
  },
];

let container: HTMLDivElement;
let root: Root;

beforeEach(() => {
  vi.useFakeTimers();
  container = document.createElement('div');
  document.body.appendChild(container);
  root = createRoot(container);
});

afterEach(() => {
  act(() => root.unmount());
  container.remove();
  vi.useRealTimers();
});

type PaletteProps = ComponentProps<typeof TeacherCommandPalette>;

const renderPalette = (overrides: Partial<PaletteProps> = {}) => {
  act(() => {
    root.render(
      <TeacherCommandPalette
        open
        onClose={vi.fn()}
        items={items}
        onSelect={vi.fn()}
        {...overrides}
      />,
    );
  });
  // El diálogo enfoca el buscador con un setTimeout de 30 ms.
  act(() => vi.advanceTimersByTime(50));
};

const getInput = () => {
  const input = document.querySelector<HTMLInputElement>('.teacher-command-input');
  if (!input) throw new Error('No se renderizó el buscador de la paleta');
  return input;
};

const typeQuery = (value: string) => {
  const input = getInput();
  Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value')?.set?.call(input, value);
  act(() => {
    input.dispatchEvent(new Event('input', { bubbles: true }));
  });
  return input;
};

const getOptions = () => Array.from(document.querySelectorAll<HTMLElement>('[role="option"]'));

const pressKey = (key: string, options: KeyboardEventInit = {}) => {
  const input = getInput();
  act(() => {
    input.dispatchEvent(new KeyboardEvent('keydown', { key, bubbles: true, ...options }));
  });
};

describe('TeacherCommandPalette', () => {
  it('no renderiza nada cuando open es false', () => {
    renderPalette({ open: false });

    expect(container.innerHTML).toBe('');
    expect(document.querySelector('.teacher-command-overlay')).toBeNull();
    expect(document.querySelector('[role="dialog"]')).toBeNull();
    expect(document.querySelector('[role="listbox"]')).toBeNull();
  });

  it('renderiza los grupos y sus opciones al abrir', () => {
    renderPalette();

    const dialog = document.querySelector('[role="dialog"]');
    expect(dialog).not.toBeNull();
    expect(dialog?.getAttribute('aria-modal')).toBe('true');

    const listbox = document.querySelector('[role="listbox"]');
    expect(listbox).not.toBeNull();
    expect(listbox?.getAttribute('aria-busy')).toBeNull();

    const groups = Array.from(document.querySelectorAll('[role="group"]'));
    expect(groups).toHaveLength(3);
    expect(groups.map((group) => group.textContent)).toEqual([
      expect.stringContaining('Secciones'),
      expect.stringContaining('Estudiantes'),
      expect.stringContaining('Acciones'),
    ]);

    const options = getOptions();
    expect(options).toHaveLength(3);
    expect(options.map((option) => option.textContent)).toEqual([
      expect.stringContaining('Cálculo I · Sección A'),
      expect.stringContaining('Lucía Vega'),
      expect.stringContaining('Guardar libro de notas'),
    ]);

    const input = getInput();
    expect(input.getAttribute('role')).toBe('combobox');
    expect(input.getAttribute('aria-expanded')).toBe('true');
    expect(input.getAttribute('aria-controls')).toBe(listbox?.id);
    expect(input.getAttribute('aria-activedescendant')).toBe(options[0].id);
    expect(document.querySelectorAll('[aria-selected="true"]')).toHaveLength(1);
  });

  it('filtra por label, description y keywords ignorando tildes y mayúsculas', () => {
    renderPalette();

    typeQuery('CALCULO');
    expect(getOptions().map((option) => option.textContent)).toEqual([
      expect.stringContaining('Cálculo I · Sección A'),
    ]);

    // "seccion" sin tilde debe encontrar el label "Sección".
    typeQuery('seccion');
    expect(getOptions()).toHaveLength(1);
    expect(getOptions()[0].textContent).toContain('Cálculo I · Sección A');

    // "lucia" sin tilde debe encontrar "Lucía".
    typeQuery('lucia');
    expect(getOptions()).toHaveLength(1);
    expect(getOptions()[0].textContent).toContain('Lucía Vega');

    // Coincidencia en description (código del estudiante).
    typeQuery('2026-0001');
    expect(getOptions()).toHaveLength(1);
    expect(getOptions()[0].textContent).toContain('Lucía Vega');

    // Coincidencia en keywords ("grabar" no aparece en label ni description).
    typeQuery('GRABAR');
    expect(getOptions()).toHaveLength(1);
    expect(getOptions()[0].textContent).toContain('Guardar libro de notas');

    // Todos los tokens deben coincidir (label + description).
    typeQuery('lucia 2026');
    expect(getOptions()).toHaveLength(1);
    expect(getOptions()[0].textContent).toContain('Lucía Vega');

    typeQuery('lucia calculo');
    expect(getOptions()).toHaveLength(0);
  });

  it('muestra el estado vacío cuando no hay coincidencias', () => {
    renderPalette();

    typeQuery('zzzz');

    expect(getOptions()).toHaveLength(0);
    expect(document.body.textContent).toContain('Sin coincidencias');
    expect(document.body.textContent).toContain('Prueba con otra palabra o revisa la ortografía.');
    expect(document.querySelector('[aria-selected="true"]')).toBeNull();
    expect(getInput().getAttribute('aria-activedescendant')).toBeNull();
  });

  it('muestra el estado de carga y bloquea la selección', () => {
    const onSelect = vi.fn();
    renderPalette({ loading: true, onSelect });

    expect(document.body.textContent).toContain('Cargando comandos…');
    expect(document.querySelector('[role="listbox"]')?.getAttribute('aria-busy')).toBe('true');
    expect(getOptions()).toHaveLength(0);
    expect(getInput().getAttribute('aria-activedescendant')).toBeNull();

    pressKey('Enter');
    expect(onSelect).not.toHaveBeenCalled();
  });

  it('navega con ArrowDown, actualiza aria-activedescendant y selecciona con Enter', () => {
    const onSelect = vi.fn();
    const onClose = vi.fn();
    renderPalette({ onSelect, onClose });

    const input = getInput();
    const options = getOptions();
    expect(input.getAttribute('aria-activedescendant')).toBe(options[0].id);

    pressKey('ArrowDown');
    expect(input.getAttribute('aria-activedescendant')).toBe(options[1].id);
    expect(options[1].getAttribute('aria-selected')).toBe('true');
    expect(options[0].getAttribute('aria-selected')).toBe('false');

    pressKey('Enter');
    expect(onSelect).toHaveBeenCalledTimes(1);
    expect(onSelect).toHaveBeenCalledWith(items[1]);
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('cierra con Escape', () => {
    const onClose = vi.fn();
    renderPalette({ onClose });

    pressKey('Escape');

    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('selecciona una opción con click', () => {
    const onSelect = vi.fn();
    const onClose = vi.fn();
    renderPalette({ onSelect, onClose });

    const option = getOptions()[2];
    act(() => option.click());

    expect(onSelect).toHaveBeenCalledTimes(1);
    expect(onSelect).toHaveBeenCalledWith(items[2]);
    expect(onClose).toHaveBeenCalledTimes(1);
  });
});
