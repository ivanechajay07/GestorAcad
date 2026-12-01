import { beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => {
  const state: { createArgs?: Record<string, unknown> } = {};
  const instance = {
    interceptors: {
      request: { use: vi.fn() },
      response: { use: vi.fn() },
    },
  };
  const create = vi.fn((config: Record<string, unknown>) => {
    state.createArgs = config;
    return instance;
  });
  return {
    state,
    instance,
    create,
    post: vi.fn(),
  };
});

vi.mock('axios', () => ({
  default: {
    create: mocks.create,
    post: mocks.post,
  },
}));

import { API_BASE_URL, renovarTokenAcceso } from './api';
import { tokenStorage } from './tokenStorage';

const LEGACY_REFRESH_TOKEN_KEY = 'gestoracad_refresh_token';

describe('api', () => {
  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    mocks.post.mockReset();
  });

  it('configura la instancia para enviar y recibir cookies', () => {
    expect(mocks.state.createArgs).toMatchObject({ withCredentials: true });
  });

  it('renueva el acceso con la cookie y persiste solo el nuevo token de acceso', async () => {
    mocks.post.mockResolvedValue({
      data: { success: true, data: { token: 'nuevo-acceso', refreshToken: 'ignorado' } },
    });
    tokenStorage.saveTokens('acceso-anterior', 'refresco-anterior', true);
    localStorage.setItem(LEGACY_REFRESH_TOKEN_KEY, 'refresco-anterior');

    const token = await renovarTokenAcceso();

    expect(mocks.post).toHaveBeenCalledWith(
      `${API_BASE_URL}/v1/auth/refresh`,
      {},
      { withCredentials: true }
    );
    expect(token).toBe('nuevo-acceso');
    expect(tokenStorage.getAccessToken()).toBe('nuevo-acceso');
    expect(localStorage.getItem(LEGACY_REFRESH_TOKEN_KEY)).toBeNull();
    expect(sessionStorage.getItem(LEGACY_REFRESH_TOKEN_KEY)).toBeNull();
  });

  it('limpia la sesión cuando la renovación con cookie falla', async () => {
    mocks.post.mockRejectedValue({ response: { status: 401 } });
    tokenStorage.saveTokens('acceso-anterior', undefined, true);

    const token = await renovarTokenAcceso();

    expect(token).toBeNull();
    expect(tokenStorage.getAccessToken()).toBeNull();
    expect(tokenStorage.isPersistent()).toBe(false);
  });
});
