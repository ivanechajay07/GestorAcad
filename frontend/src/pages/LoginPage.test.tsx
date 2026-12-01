import { act } from 'react';
import { createRoot, type Root } from 'react-dom/client';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthProvider } from '../contexts/AuthContext';
import { ThemeProvider } from '../contexts/ThemeContext';
import { tokenStorage } from '../services/tokenStorage';
import { LoginPage } from './LoginPage';

(globalThis as { IS_REACT_ACT_ENVIRONMENT?: boolean }).IS_REACT_ACT_ENVIRONMENT = true;

const mocks = vi.hoisted(() => ({
  login: vi.fn(),
  logout: vi.fn(),
  forgotPassword: vi.fn(),
  resetPassword: vi.fn(),
  refresh: vi.fn(),
  getProfile: vi.fn(),
  heartbeat: vi.fn(),
  changePassword: vi.fn(),
  updateProfile: vi.fn(),
  verifyMfa: vi.fn(),
  getMfaStatus: vi.fn(),
  setupMfa: vi.fn(),
  confirmMfa: vi.fn(),
  disableMfa: vi.fn(),
}));

vi.mock('../services/authService', () => ({
  authService: {
    login: mocks.login,
    logout: mocks.logout,
    forgotPassword: mocks.forgotPassword,
    resetPassword: mocks.resetPassword,
    refresh: mocks.refresh,
    getProfile: mocks.getProfile,
    heartbeat: mocks.heartbeat,
    changePassword: mocks.changePassword,
    updateProfile: mocks.updateProfile,
    verifyMfa: mocks.verifyMfa,
    getMfaStatus: mocks.getMfaStatus,
    setupMfa: mocks.setupMfa,
    confirmMfa: mocks.confirmMfa,
    disableMfa: mocks.disableMfa,
  },
}));

const authenticatedLogin = {
  success: true,
  message: 'OK',
  timestamp: '2026-11-27T10:00:00',
  data: {
    token: 'acceso-mfa',
    tokenType: 'Bearer',
    expiresIn: 3600,
    refreshToken: '',
    refreshExpiresIn: 86400,
    user: {
      id: 1,
      username: 'admin.rectoria',
      email: 'admin@gestoracad.edu',
      firstName: 'Admin',
      lastName: 'Rectoría',
      fullName: 'Admin Rectoría',
      active: true,
      accountLocked: false,
      roles: ['ROLE_UNIVERSIDAD'],
      permissions: [],
    },
    roles: ['ROLE_UNIVERSIDAD'],
    permissions: [],
  },
};

let container: HTMLDivElement;
let root: Root;

const findButton = (label: string): HTMLButtonElement | undefined =>
  Array.from(document.querySelectorAll<HTMLButtonElement>('button')).find((button) =>
    (button.textContent ?? '').includes(label)
  );

const setInputValue = (input: HTMLInputElement, value: string) => {
  Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value')?.set?.call(input, value);
  act(() => {
    input.dispatchEvent(new Event('input', { bubbles: true }));
  });
};

const renderPage = async () => {
  await act(async () => {
    root.render(
      <MemoryRouter initialEntries={['/login']}>
        <ThemeProvider>
          <AuthProvider>
            <LoginPage />
          </AuthProvider>
        </ThemeProvider>
      </MemoryRouter>
    );
  });
};

const openRecovery = async () => {
  const trigger = findButton('¿Olvidaste tu contraseña?');
  expect(trigger).toBeTruthy();
  await act(async () => {
    trigger?.click();
  });
};

const submitRecovery = async () => {
  const form = document.querySelector<HTMLFormElement>('.login-modal-form');
  expect(form).toBeTruthy();
  await act(async () => {
    form?.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
  });
};

const submitCredentials = async (username = 'admin.rectoria', password = 'ClaveSegura2026!') => {
  setInputValue(document.querySelector<HTMLInputElement>('#login-username')!, username);
  setInputValue(document.querySelector<HTMLInputElement>('#login-password')!, password);
  const form = document.querySelector<HTMLFormElement>('.login-form-body');
  expect(form).toBeTruthy();
  await act(async () => {
    form?.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
  });
};

const submitMfaCode = async (code: string) => {
  const input = document.querySelector<HTMLInputElement>('#login-mfa-code');
  expect(input).toBeTruthy();
  setInputValue(input!, code);
  const form = input?.closest('form');
  expect(form).toBeTruthy();
  await act(async () => {
    form?.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
  });
};

describe('LoginPage', () => {
  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    mocks.forgotPassword.mockReset();
    mocks.forgotPassword.mockResolvedValue({ success: true, data: null });
    mocks.login.mockReset();
    mocks.login.mockResolvedValue(authenticatedLogin);
    mocks.verifyMfa.mockReset();
    mocks.heartbeat.mockReset();
    mocks.heartbeat.mockResolvedValue({ success: true, data: null });
    mocks.getProfile.mockReset();
    container = document.createElement('div');
    document.body.appendChild(container);
    root = createRoot(container);
  });

  afterEach(() => {
    act(() => root.unmount());
    container.remove();
  });

  it('abre el formulario de recuperación y muestra el mensaje genérico', async () => {
    await renderPage();
    await openRecovery();

    const email = document.querySelector<HTMLInputElement>('#login-recovery-email');
    expect(email).toBeTruthy();
    setInputValue(email!, 'docente@gestoracad.edu');

    await submitRecovery();

    expect(mocks.forgotPassword).toHaveBeenCalledWith('docente@gestoracad.edu');
    expect(document.body.textContent).toContain('Si el correo está registrado, recibirás instrucciones.');
  });

  it('mantiene el mensaje genérico ante respuestas del backend', async () => {
    mocks.forgotPassword.mockRejectedValue({ response: { status: 429 } });
    await renderPage();
    await openRecovery();

    setInputValue(document.querySelector<HTMLInputElement>('#login-recovery-email')!, 'alguien@gestoracad.edu');
    await submitRecovery();

    expect(document.body.textContent).toContain('Si el correo está registrado, recibirás instrucciones.');
  });

  it('informa cuando falla la conexión de red', async () => {
    mocks.forgotPassword.mockRejectedValue(new Error('Network Error'));
    await renderPage();
    await openRecovery();

    setInputValue(document.querySelector<HTMLInputElement>('#login-recovery-email')!, 'alguien@gestoracad.edu');
    await submitRecovery();

    expect(document.body.textContent).toContain('No se pudo conectar con el servidor');
    expect(document.body.textContent).not.toContain('Si el correo está registrado');
  });

  it('mantiene el login normal sin MFA y guarda la sesión', async () => {
    await renderPage();
    await submitCredentials();

    expect(mocks.login).toHaveBeenCalledWith({
      usernameOrEmail: 'admin.rectoria',
      password: 'ClaveSegura2026!',
    });
    expect(tokenStorage.getAccessToken()).toBe('acceso-mfa');
    expect(document.body.textContent).toContain('¡Acceso concedido!');
  });

  it('muestra el paso de verificación cuando el login devuelve un desafío MFA', async () => {
    mocks.login.mockResolvedValue({
      success: true,
      data: { mfaRequired: true, mfaToken: 'desafio-temporal' },
    });
    mocks.verifyMfa.mockResolvedValue(authenticatedLogin);

    await renderPage();
    await submitCredentials();

    expect(document.body.textContent).toContain('Verificación en dos pasos');
    const codeInput = document.querySelector<HTMLInputElement>('#login-mfa-code');
    expect(codeInput).toBeTruthy();
    expect(codeInput?.getAttribute('inputmode')).toBe('numeric');
    expect(codeInput?.getAttribute('autocomplete')).toBe('one-time-code');
    expect(tokenStorage.getAccessToken()).toBeNull();

    await submitMfaCode('123456');

    expect(mocks.verifyMfa).toHaveBeenCalledWith('desafio-temporal', '123456');
    expect(tokenStorage.getAccessToken()).toBe('acceso-mfa');
    expect(document.body.textContent).toContain('¡Acceso concedido!');
  });

  it('muestra un error con código inválido y permite reintentar', async () => {
    mocks.login.mockResolvedValue({
      success: true,
      data: { mfaRequired: true, mfaToken: 'desafio-temporal' },
    });
    mocks.verifyMfa.mockRejectedValueOnce({ response: { status: 401 } });

    await renderPage();
    await submitCredentials();
    await submitMfaCode('000000');

    expect(document.body.textContent).toContain('no es válido o ha expirado');
    expect(document.querySelector<HTMLInputElement>('#login-mfa-code')?.value).toBe('');
    expect(tokenStorage.getAccessToken()).toBeNull();

    mocks.verifyMfa.mockResolvedValueOnce(authenticatedLogin);
    await submitMfaCode('654321');

    expect(mocks.verifyMfa).toHaveBeenCalledTimes(2);
    expect(mocks.verifyMfa).toHaveBeenLastCalledWith('desafio-temporal', '654321');
    expect(tokenStorage.getAccessToken()).toBe('acceso-mfa');
  });

  it('permite volver a las credenciales desde el paso MFA', async () => {
    mocks.login.mockResolvedValue({
      success: true,
      data: { mfaRequired: true, mfaToken: 'desafio-temporal' },
    });

    await renderPage();
    await submitCredentials();

    const back = findButton('Volver');
    expect(back).toBeTruthy();
    await act(async () => {
      back?.click();
    });

    expect(document.querySelector('#login-username')).toBeTruthy();
    expect(document.querySelector('#login-mfa-code')).toBeNull();
  });
});
