import { act } from 'react';
import { createRoot, type Root } from 'react-dom/client';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { LoadErrorPanel } from './LoadErrorPanel';

(globalThis as { IS_REACT_ACT_ENVIRONMENT?: boolean }).IS_REACT_ACT_ENVIRONMENT = true;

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

describe('LoadErrorPanel', () => {
  it('muestra el error como alerta y permite reintentar', () => {
    const onRetry = vi.fn();
    act(() =>
      root.render(
        <LoadErrorPanel
          title="No se pudo cargar el padrón"
          message="La conexión falló."
          onRetry={onRetry}
        />
      )
    );

    const alert = document.querySelector('[role="alert"]');
    expect(alert).not.toBeNull();
    expect(alert?.textContent).toContain('La conexión falló.');

    const retry = Array.from(alert?.querySelectorAll<HTMLButtonElement>('button') ?? [])
      .find((button) => button.textContent?.includes('Reintentar'));
    expect(retry).not.toBeUndefined();
    act(() => retry?.click());
    expect(onRetry).toHaveBeenCalledTimes(1);
  });
});
