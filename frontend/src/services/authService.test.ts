import { beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => ({
  post: vi.fn(),
  get: vi.fn(),
  put: vi.fn(),
}));

vi.mock('./api', () => ({ default: mocks }));

import { authService } from './authService';

describe('authService', () => {
  beforeEach(() => {
    mocks.post.mockReset();
    mocks.get.mockReset();
    mocks.put.mockReset();
    mocks.post.mockResolvedValue({ data: { success: true, data: null } });
  });

  it('renueva el acceso sin enviar el token de refresco en el cuerpo', async () => {
    mocks.post.mockResolvedValue({
      data: { success: true, data: { token: 'nuevo', refreshToken: 'nuevo-refresco' } },
    });

    const respuesta = await authService.refresh();

    expect(mocks.post).toHaveBeenCalledWith('/v1/auth/refresh', {});
    expect(respuesta.data?.token).toBe('nuevo');
  });

  it('cierra la sesión sin exponer el token de refresco', async () => {
    await authService.logout();

    expect(mocks.post).toHaveBeenCalledWith('/v1/auth/logout');
  });

  it('publica el usernameOrEmail y la contraseña en el login', async () => {
    await authService.login({ usernameOrEmail: 'admin.rectoria', password: 'ClaveSegura2026!' });

    expect(mocks.post).toHaveBeenCalledWith('/v1/auth/login', {
      usernameOrEmail: 'admin.rectoria',
      password: 'ClaveSegura2026!',
    });
  });

  it('solicita la recuperación con el correo indicado', async () => {
    await authService.forgotPassword('docente@gestoracad.edu');

    expect(mocks.post).toHaveBeenCalledWith('/v1/auth/forgot-password', {
      email: 'docente@gestoracad.edu',
    });
  });

  it('envía el token y la nueva contraseña al restablecer', async () => {
    await authService.resetPassword('token-de-correo', 'NuevaClave2026!');

    expect(mocks.post).toHaveBeenCalledWith('/v1/auth/reset-password', {
      token: 'token-de-correo',
      nuevaContrasena: 'NuevaClave2026!',
    });
  });

  it('completa el desafío MFA con el token temporal y el código', async () => {
    mocks.post.mockResolvedValue({
      data: { success: true, data: { token: 'acceso-mfa', user: {}, roles: [], permissions: [] } },
    });

    const respuesta = await authService.verifyMfa('desafio-temporal', '123456');

    expect(mocks.post).toHaveBeenCalledWith('/v1/auth/mfa/verify', {
      mfaToken: 'desafio-temporal',
      code: '123456',
    });
    expect(respuesta.data?.token).toBe('acceso-mfa');
  });

  it('consulta el estado de MFA del usuario autenticado', async () => {
    mocks.get.mockResolvedValue({ data: { success: true, data: { enabled: true } } });

    const respuesta = await authService.getMfaStatus();

    expect(mocks.get).toHaveBeenCalledWith('/v1/auth/mfa/status');
    expect(respuesta.data?.enabled).toBe(true);
  });

  it('solicita la configuración de MFA', async () => {
    mocks.post.mockResolvedValue({
      data: {
        success: true,
        data: {
          secret: 'JBSWY3DPEHPK3PXP',
          otpauthUri: 'otpauth://totp/GestorAcademico:demo?secret=JBSWY3DPEHPK3PXP',
          recoveryCodes: ['AAAA-BBBB', 'CCCC-DDDD'],
        },
      },
    });

    const respuesta = await authService.setupMfa();

    expect(mocks.post).toHaveBeenCalledWith('/v1/auth/mfa/setup');
    expect(respuesta.data?.recoveryCodes).toHaveLength(2);
  });

  it('confirma el código para activar MFA', async () => {
    mocks.post.mockResolvedValue({ data: { success: true, data: { enabled: true } } });

    const respuesta = await authService.confirmMfa('654321');

    expect(mocks.post).toHaveBeenCalledWith('/v1/auth/mfa/confirm', { code: '654321' });
    expect(respuesta.data?.enabled).toBe(true);
  });

  it('desactiva MFA con contraseña y código', async () => {
    mocks.post.mockResolvedValue({ data: { success: true, data: { enabled: false } } });

    const respuesta = await authService.disableMfa('ClaveSegura2026!', '112233');

    expect(mocks.post).toHaveBeenCalledWith('/v1/auth/mfa/disable', {
      password: 'ClaveSegura2026!',
      code: '112233',
    });
    expect(respuesta.data?.enabled).toBe(false);
  });
});
