/**
 * Almacenamiento unificado de la sesión en el navegador.
 *
 * Si el usuario marca "Mantener sesión activa" los datos de sesión se guardan
 * en `localStorage` (persisten al cerrar el navegador). En caso contrario se usa
 * `sessionStorage`, de modo que la sesión desaparece al cerrar la pestaña.
 *
 * El token de refresco ya no se persiste: el backend lo entrega en una cookie
 * HttpOnly (`gestoracad_refresh`), fuera del alcance de JavaScript.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */

const ACCESS_TOKEN_KEY = 'gestoracad_token';
const USER_KEY = 'gestoracad_user';
const REMEMBER_KEY = 'gestoracad_remember';

/**
 * Clave heredada de versiones anteriores que sí persistían el refresh token.
 * Solo se usa para purgarla de los navegadores que aún la conserven.
 */
const LEGACY_REFRESH_TOKEN_KEY = 'gestoracad_refresh_token';

const almacenes = (): Storage[] => [localStorage, sessionStorage];

const leerDeAmbos = (clave: string): string | null => {
  for (const almacen of almacenes()) {
    const valor = almacen.getItem(clave);
    if (valor) return valor;
  }
  return null;
};

const eliminarDeAmbos = (clave: string): void => {
  for (const almacen of almacenes()) {
    almacen.removeItem(clave);
  }
};

const almacenPara = (persistente: boolean): Storage => (persistente ? localStorage : sessionStorage);

const esPersistente = (): boolean => leerDeAmbos(REMEMBER_KEY) === 'true';

export const tokenStorage = {
  /** Indica si la sesión se guardó de forma persistente. */
  isPersistent(): boolean {
    return esPersistente();
  },

  getAccessToken(): string | null {
    return leerDeAmbos(ACCESS_TOKEN_KEY);
  },

  /**
   * Guarda el token de acceso en el almacén elegido.
   *
   * El segundo parámetro se mantiene por compatibilidad con las llamadas
   * existentes, pero se ignora: el refresh token vive en una cookie HttpOnly y
   * nunca debe guardarse en el almacenamiento del navegador.
   */
  saveTokens(accessToken: string, _refreshToken: string | undefined, persistente: boolean): void {
    const almacen = almacenPara(persistente);
    eliminarDeAmbos(ACCESS_TOKEN_KEY);
    eliminarDeAmbos(LEGACY_REFRESH_TOKEN_KEY);
    almacen.setItem(ACCESS_TOKEN_KEY, accessToken);
    almacen.setItem(REMEMBER_KEY, String(persistente));
  },

  getUser<T extends { username: string } = { username: string }>(): T | null {
    const guardado = leerDeAmbos(USER_KEY);
    if (!guardado) return null;
    try {
      const parseado = JSON.parse(guardado) as T | null;
      if (!parseado || typeof parseado.username !== 'string') return null;
      return parseado;
    } catch {
      return null;
    }
  },

  saveUser(user: { username: string } | null, persistente: boolean = esPersistente()): void {
    eliminarDeAmbos(USER_KEY);
    if (user) {
      almacenPara(persistente).setItem(USER_KEY, JSON.stringify(user));
    }
  },

  /** Elimina todos los datos de sesión de ambos almacenes. */
  clear(): void {
    eliminarDeAmbos(ACCESS_TOKEN_KEY);
    eliminarDeAmbos(USER_KEY);
    eliminarDeAmbos(REMEMBER_KEY);
    // Purga cualquier refresh token que haya quedado de versiones anteriores.
    eliminarDeAmbos(LEGACY_REFRESH_TOKEN_KEY);
  },
};

export const CLAVES_SESION = {
  accessToken: ACCESS_TOKEN_KEY,
  user: USER_KEY,
  remember: REMEMBER_KEY,
} as const;
