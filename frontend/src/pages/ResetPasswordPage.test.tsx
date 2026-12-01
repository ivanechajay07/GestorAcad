import { act } from 'react';
import { createRoot, type Root } from 'react-dom/client';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ThemeProvider } from '../contexts/ThemeContext';
import { ResetPasswordPage } from './ResetPasswordPage';

(globalThis as { IS_REACT_ACT_ENVIRONMENT?: boolean }).IS_REACT_ACT_ENVIRONMENT = true;

const mocks = vi.hoisted(() => ({
  resetPassword: vi.fn(),
}));

vi.mock('../services/authService', () => ({
  authService: {
    resetPassword: mocks.resetPassword,
  },
}));

let container: HTMLDivElement;
let root: Root;

const setInputValue = (input: HTMLInputElement, value: string) => {
  Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value')?.set?.call(input, value);
  act(() => {
    input.dispatchEvent(new Event('input', { bubbles: true }));
  });
};

const renderPage = async (url = '/reset-password?token=token-valido') => {
  await act(async () => {
    root.render(
      <MemoryRouter initialEntries={[url]}>
        <ThemeProvider>
          <ResetPasswordPage />
        </ThemeProvider>
      </MemoryRouter>
    );
  });
};

const fillPasswords = (password: string, confirmPassword: string) => {
  setInputValue(document.querySelector<HTMLInputElement>('#reset-password')!, password);
  setInputValue(document.querySelector<HTMLInputElement>('#reset-password-confirm')!, confirmPassword);
};

const submit = async () => {
  const form = document.querySelector<HTMLFormElement>('form.login-form-body');
  expect(form).toBeTruthy();
  await act(async () => {
    form?.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
  });
};

describe('ResetPasswordPage', () => {
  beforeEach(() => {
    mocks.resetPassword.mockReset();
    mocks.resetPassword.mockResolvedValue({ success: true, data: null });
    container = document.createElement('div');
    document.body.appendChild(container);
    root = createRoot(container);
  });

  afterEach(() => {
    act(() => root.unmount());
    container.remove();
  });

  it('muestra un estado inválido cuando falta el token', async () => {
    await renderPage('/reset-password');

    expect(document.body.textContent).toContain('inválido');
    expect(document.querySelector('form.login-form-body')).toBeNull();
    expect(document.querySelector('a[href="/login?recuperar=1"]')).not.toBeNull();
  });

  it('valida que las contraseñas coincidan antes de llamar al servicio', async () => {
    await renderPage();
    fillPasswords('NuevaClave2026!', 'OtraClave2026!');

    await submit();

    expect(mocks.resetPassword).not.toHaveBeenCalled();
    expect(document.body.textContent).toContain('Las contraseñas no coinciden.');
  });

  it('valida la longitud mínima de la contraseña', async () => {
    await renderPage();
    fillPasswords('corta', 'corta');

    await submit();

    expect(mocks.resetPassword).not.toHaveBeenCalled();
    expect(document.body.textContent).toContain('al menos 8 caracteres');
  });

  it('restablece la contraseña y muestra la confirmación', async () => {
    await renderPage('/reset-password?token=token-valido');
    fillPasswords('NuevaClave2026!', 'NuevaClave2026!');

    await submit();

    expect(mocks.resetPassword).toHaveBeenCalledWith('token-valido', 'NuevaClave2026!');
    expect(document.body.textContent).toContain('Contraseña actualizada');
    expect(document.querySelector('a[href="/login"]')).not.toBeNull();
  });

  it('informa cuando el token es inválido o expirado', async () => {
    mocks.resetPassword.mockRejectedValue({ response: { status: 400 } });
    await renderPage('/reset-password?token=expirado');
    fillPasswords('NuevaClave2026!', 'NuevaClave2026!');

    await submit();

    expect(document.body.textContent).toContain('inválido o ha expirado');
    expect(document.querySelector('a[href="/login?recuperar=1"]')).not.toBeNull();
  });
});
