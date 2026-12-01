import { act } from 'react';
import { createRoot, type Root } from 'react-dom/client';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ToastProvider } from '../contexts/ToastContext';
import { ProfilePage } from './ProfilePage';

(globalThis as { IS_REACT_ACT_ENVIRONMENT?: boolean }).IS_REACT_ACT_ENVIRONMENT = true;

const mocks = vi.hoisted(() => ({
  getMfaStatus: vi.fn(),
  setupMfa: vi.fn(),
  confirmMfa: vi.fn(),
  disableMfa: vi.fn(),
  changePassword: vi.fn(),
  updateProfile: vi.fn(),
  updateUser: vi.fn(),
}));

vi.mock('../contexts/AuthContext', () => ({
  useAuth: () => ({
    user: {
      id: 1,
      username: 'admin.rectoria',
      email: 'admin@gestoracad.edu',
      firstName: 'Admin',
      lastName: 'Rectoría',
      fullName: 'Admin Rectoría',
      roles: ['ROLE_UNIVERSIDAD'],
      permissions: ['USUARIO_VER'],
    },
    roles: ['ROLE_UNIVERSIDAD'],
    permissions: ['USUARIO_VER'],
    updateUser: mocks.updateUser,
  }),
}));

vi.mock('../services/authService', () => ({
  authService: {
    getMfaStatus: mocks.getMfaStatus,
    setupMfa: mocks.setupMfa,
    confirmMfa: mocks.confirmMfa,
    disableMfa: mocks.disableMfa,
    changePassword: mocks.changePassword,
    updateProfile: mocks.updateProfile,
  },
}));

const setupPayload = {
  secret: 'JBSWY3DPEHPK3PXP',
  otpauthUri: 'otpauth://totp/GestorAcademico:admin?secret=JBSWY3DPEHPK3PXP',
  recoveryCodes: ['AAAA-BBBB', 'CCCC-DDDD', 'EEEE-FFFF'],
};

const findButton = (label: string): HTMLButtonElement | undefined =>
  Array.from(document.querySelectorAll<HTMLButtonElement>('button')).find(
    (button) => (button.textContent ?? '').trim() === label
  );

const setInputValue = (input: HTMLInputElement, value: string) => {
  Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value')?.set?.call(input, value);
  act(() => {
    input.dispatchEvent(new Event('input', { bubbles: true }));
  });
};

const submitFormOf = async (selector: string) => {
  const form = document.querySelector<HTMLFormElement>(selector)?.closest('form');
  expect(form).toBeTruthy();
  await act(async () => {
    form?.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
  });
};

describe('ProfilePage MFA', () => {
  let container: HTMLDivElement;
  let root: Root;

  beforeEach(() => {
    container = document.createElement('div');
    document.body.appendChild(container);
    root = createRoot(container);

    mocks.getMfaStatus.mockReset();
    mocks.setupMfa.mockReset();
    mocks.confirmMfa.mockReset();
    mocks.disableMfa.mockReset();
    mocks.getMfaStatus.mockResolvedValue({ success: true, data: { enabled: false } });
    mocks.setupMfa.mockResolvedValue({ success: true, data: setupPayload });
    mocks.confirmMfa.mockResolvedValue({ success: true, data: { enabled: true } });
    mocks.disableMfa.mockResolvedValue({ success: true, data: { enabled: false } });
  });

  afterEach(() => {
    act(() => root.unmount());
    container.remove();
  });

  const renderPage = async () => {
    await act(async () => {
      root.render(
        <MemoryRouter>
          <ToastProvider>
            <ProfilePage />
          </ToastProvider>
        </MemoryRouter>
      );
    });
  };

  const openSetup = async () => {
    const button = findButton('Activar MFA');
    expect(button).toBeTruthy();
    await act(async () => {
      button?.click();
      await Promise.resolve();
    });
  };

  it('muestra el secreto y los códigos de recuperación al activar MFA', async () => {
    await renderPage();
    await openSetup();

    expect(mocks.setupMfa).toHaveBeenCalledTimes(1);
    expect(document.body.textContent).toContain(setupPayload.secret);
    expect(document.body.textContent).toContain(setupPayload.otpauthUri);
    setupPayload.recoveryCodes.forEach((code) => {
      expect(document.body.textContent).toContain(code);
    });
  });

  it('oculta el secreto y los códigos al cerrar el modal', async () => {
    await renderPage();
    await openSetup();

    const cancel = findButton('Cancelar');
    expect(cancel).toBeTruthy();
    await act(async () => {
      cancel?.click();
    });

    expect(document.body.textContent).not.toContain(setupPayload.secret);
    expect(document.body.textContent).not.toContain(setupPayload.recoveryCodes[0]);
  });

  it('confirma el código y deja MFA activado', async () => {
    await renderPage();
    await openSetup();

    setInputValue(document.querySelector<HTMLInputElement>('#mfa-confirm-code')!, '123456');
    await submitFormOf('#mfa-confirm-code');

    expect(mocks.confirmMfa).toHaveBeenCalledWith('123456');
    expect(document.body.textContent).toContain('Activado');
  });

  it('desactiva MFA con contraseña y código', async () => {
    mocks.getMfaStatus
      .mockResolvedValueOnce({ success: true, data: { enabled: true } })
      .mockResolvedValueOnce({ success: true, data: { enabled: false } });
    await renderPage();

    const open = findButton('Desactivar MFA');
    expect(open).toBeTruthy();
    await act(async () => {
      open?.click();
    });

    setInputValue(document.querySelector<HTMLInputElement>('#mfa-disable-password')!, 'ClaveSegura2026!');
    setInputValue(document.querySelector<HTMLInputElement>('#mfa-disable-code')!, '654321');
    await submitFormOf('#mfa-disable-code');

    expect(mocks.disableMfa).toHaveBeenCalledWith('ClaveSegura2026!', '654321');
    expect(document.body.textContent).toContain('Desactivado');
  });
});
