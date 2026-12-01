import { act } from 'react';
import { createRoot, type Root } from 'react-dom/client';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { evaluatePassword } from '../../utils/passwordPolicy';
import { FormField } from './FormField';
import { PasswordInput } from './PasswordInput';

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

describe('FormField y PasswordInput', () => {
  it('muestra indicador obligatorio, opcional, válido y error accesible', () => {
    act(() =>
      root.render(
        <div>
          <FormField label="Nombre" required valid>
            <input value="María" onChange={vi.fn()} />
          </FormField>
          <FormField label="Teléfono" optional error="Formato inválido">
            <input value="abc" onChange={vi.fn()} />
          </FormField>
        </div>
      )
    );

    expect(container.querySelector('.field-required')?.textContent).toBe('*');
    expect(container.querySelector('.field-valid-badge')).not.toBeNull();
    expect(container.querySelector('.field-optional')?.textContent).toBe('Opcional');
    expect(container.querySelector('[role="alert"]')?.textContent).toContain('Formato inválido');
  });

  it('alterna la visibilidad de la contraseña y valida requisitos en vivo', () => {
    act(() =>
      root.render(
        <PasswordInput id="pwd" value="ClaveSegura1!" showRules onChange={vi.fn()} />
      )
    );

    const input = container.querySelector<HTMLInputElement>('#pwd')!;
    const toggle = container.querySelector<HTMLButtonElement>('.password-toggle-btn')!;
    const expectedRules = evaluatePassword('ClaveSegura1!').length;
    expect(input.type).toBe('password');
    expect(container.querySelectorAll('.password-rules li.is-valid')).toHaveLength(expectedRules);

    act(() => toggle.click());
    expect(input.type).toBe('text');
    expect(toggle.getAttribute('aria-pressed')).toBe('true');
  });
});
