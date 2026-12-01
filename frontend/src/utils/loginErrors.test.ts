import { describe, expect, it } from 'vitest';
import { resolveLoginError, resolveMfaError } from './loginErrors';

describe('resolveLoginError', () => {
  it('prioriza el mensaje de negocio enviado por la API', () => {
    expect(
      resolveLoginError({
        response: { status: 401, data: { message: 'Credenciales inválidas o usuario inactivo' } },
      })
    ).toBe('Credenciales inválidas o usuario inactivo');
  });

  it('explica los intentos fallidos y el bloqueo temporal', () => {
    expect(resolveLoginError({ response: { status: 429 } })).toContain('Demasiados intentos');
    expect(resolveLoginError({ response: { status: 423 } })).toContain('bloqueada temporalmente');
  });

  it('informa credenciales incorrectas cuando no hay mensaje', () => {
    expect(resolveLoginError({ response: { status: 401 } })).toBe('Usuario o contraseña incorrectos.');
  });

  it('distingue un fallo de conexión de un error de credenciales', () => {
    expect(resolveLoginError(new Error('Network Error'))).toContain('No se pudo conectar con el servidor');
    expect(resolveLoginError(null)).toContain('No se pudo conectar con el servidor');
  });

  it('conserva el mensaje técnico como último recurso', () => {
    expect(resolveLoginError({ response: { status: 500 }, message: 'Error interno' })).toBe('Error interno');
  });
});

describe('resolveMfaError', () => {
  it('explica un código inválido y permite reintentar', () => {
    expect(resolveMfaError({ response: { status: 401 } })).toContain('no es válido o ha expirado');
    expect(resolveMfaError({ response: { status: 400 } })).toContain('Inténtalo de nuevo');
  });

  it('informa el bloqueo temporal por demasiados intentos', () => {
    expect(resolveMfaError({ response: { status: 423 } })).toContain('bloqueada temporalmente');
    expect(resolveMfaError({ response: { status: 429 } })).toContain('Demasiados intentos');
  });

  it('distingue un fallo de conexión y prioriza el mensaje de la API', () => {
    expect(resolveMfaError(new Error('Network Error'))).toContain('No se pudo conectar con el servidor');
    expect(resolveMfaError({ response: { status: 400, data: { message: 'Código agotado' } } })).toBe('Código agotado');
  });
});
