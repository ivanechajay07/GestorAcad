import { beforeEach, describe, expect, it, vi } from 'vitest';

const mocks = vi.hoisted(() => ({
  get: vi.fn(),
  post: vi.fn(),
  put: vi.fn(),
}));

vi.mock('./api', () => ({ default: mocks }));

import { requestService } from './requestService';

describe('requestService.resolveRequest', () => {
  beforeEach(() => {
    Object.values(mocks).forEach((mock) => mock.mockReset());
    mocks.put.mockResolvedValue({ data: { success: true, data: null } });
  });

  it('envía la sección destino cuando se define', async () => {
    await requestService.resolveRequest(12, 'APROBADA', 'Cambio autorizado', 34);

    expect(mocks.put).toHaveBeenCalledWith('/v1/requests/12', {
      status: 'APROBADA',
      response: 'Cambio autorizado',
      targetSectionId: 34,
    });
  });

  it('omite la sección destino cuando no se define', async () => {
    await requestService.resolveRequest(12, 'RECHAZADA', 'No cumple requisitos');

    const body = mocks.put.mock.calls[0]?.[1] as Record<string, unknown>;
    expect(body).not.toHaveProperty('targetSectionId');
  });
});
