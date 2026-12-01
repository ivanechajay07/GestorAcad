import { act } from 'react';
import { createRoot, type Root } from 'react-dom/client';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { Modal } from './Modal';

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

describe('Modal', () => {
  it('cierra directamente cuando no hay cambios sin guardar', () => {
    const onClose = vi.fn();
    act(() =>
      root.render(
        <Modal title="Nuevo registro" onClose={onClose}>
          <p>Contenido</p>
        </Modal>
      )
    );

    const closeBtn = document.querySelector<HTMLButtonElement>('.modal-close')!;
    act(() => closeBtn.click());
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('solicita confirmación antes de descartar cambios cuando isDirty es verdadero', () => {
    const onClose = vi.fn();
    act(() =>
      root.render(
        <Modal title="Editar estudiante" isDirty onClose={onClose}>
          <p>Formulario</p>
        </Modal>
      )
    );

    const closeBtn = document.querySelector<HTMLButtonElement>('.modal-close')!;
    act(() => closeBtn.click());

    expect(onClose).not.toHaveBeenCalled();
    const confirmBar = document.querySelector('[role="alertdialog"]');
    expect(confirmBar).not.toBeNull();

    const buttons = Array.from(confirmBar!.querySelectorAll<HTMLButtonElement>('button'));
    act(() => buttons[0].click());
    expect(onClose).not.toHaveBeenCalled();
    expect(document.querySelector('[role="alertdialog"]')).toBeNull();

    act(() => {
      document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
    });
    const discardBtn = document.querySelectorAll<HTMLButtonElement>('[role="alertdialog"] button')[1];
    act(() => discardBtn.click());
    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('sólo cierra el modal superior al presionar Escape', () => {
    const closeOuter = vi.fn();
    const closeInner = vi.fn();

    act(() =>
      root.render(
        <>
          <Modal title="Modal padre" onClose={closeOuter}>
            <p>Contenido padre</p>
          </Modal>
          <Modal title="Modal hijo" onClose={closeInner}>
            <p>Contenido hijo</p>
          </Modal>
        </>
      )
    );

    act(() => {
      document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
    });
    expect(closeInner).toHaveBeenCalledTimes(1);
    expect(closeOuter).not.toHaveBeenCalled();

    act(() =>
      root.render(
        <Modal title="Modal padre" onClose={closeOuter}>
          <p>Contenido padre</p>
        </Modal>
      )
    );

    act(() => {
      document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
    });
    expect(closeOuter).toHaveBeenCalledTimes(1);
  });
});
