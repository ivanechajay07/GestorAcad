import { expect, type Page } from '@playwright/test';

export const DEMO_USERS = {
  admin: { username: 'admin', password: 'gestor123' },
  docente: { username: 'carlos', password: 'docente123' },
  estudiante: { username: 'lucia', password: 'alumno123' },
} as const;

export interface RuntimeGuard {
  /** Permite errores de consola cuyo texto coincida con alguno de los patrones. */
  allow: (...patterns: RegExp[]) => void;
  /** Permite errores de red cuyo URL coincida con alguno de los patrones. */
  allowUrl: (...patterns: RegExp[]) => void;
  /** Falla el test si se acumuló algún error no permitido. */
  assertClean: () => void;
  errors: string[];
}

const guards = new WeakMap<Page, RuntimeGuard>();

/**
 * Errores de red esperados por el diseño actual y que no son fallos de JS:
 * el sidebar consulta la universidad activa incluso para perfiles sin permiso
 * y el backend responde 403. El navegador registra ese 403 en consola.
 */
const EXPECTED_NETWORK_ERRORS = [/\/api\/v1\/university\/active(?:[?#]|$)/];

const isExpectedNetworkMessage = (url: string, allowedUrls: RegExp[]): boolean =>
  Boolean(url) && [...EXPECTED_NETWORK_ERRORS, ...allowedUrls].some((pattern) => pattern.test(url));

/**
 * Instala capturadores de `pageerror` y `console.error` y devuelve un guard
 * para comprobar al final del test que no aparecieron errores de ejecución.
 * Debe invocarse antes de navegar para no perder eventos tempranos.
 */
export const expectNoRuntimeErrors = (page: Page): RuntimeGuard => {
  const existing = guards.get(page);
  if (existing) return existing;

  const errors: string[] = [];
  const allowedMessages: RegExp[] = [];
  const allowedUrls: RegExp[] = [];

  const record = (source: string, text: string) => {
    if (allowedMessages.some((pattern) => pattern.test(text))) return;
    errors.push(`${source}: ${text}`);
  };

  page.on('pageerror', (error) => record('pageerror', error.message));
  page.on('console', (message) => {
    if (message.type() !== 'error') return;
    const url = message.location().url;
    if (isExpectedNetworkMessage(url, allowedUrls)) return;
    record('console.error', message.text());
  });

  const guard: RuntimeGuard = {
    errors,
    allow: (...patterns) => allowedMessages.push(...patterns),
    allowUrl: (...patterns) => allowedUrls.push(...patterns),
    assertClean: () => {
      expect(
        errors,
        `Se detectaron errores de ejecución en el navegador:\n${errors.join('\n')}`
      ).toEqual([]);
    },
  };

  guards.set(page, guard);
  return guard;
};

/** Inicia sesión con las credenciales demo y espera a que cargue el panel. */
export const login = async (page: Page, username: string, password: string): Promise<void> => {
  await page.goto('/login');
  await expect(page.getByRole('heading', { name: 'Iniciar sesión', exact: true })).toBeVisible();
  await page.getByLabel('Usuario o correo institucional').fill(username);
  await page.getByLabel('Contraseña', { exact: true }).fill(password);
  await page.getByRole('button', { name: 'Ingresar a la plataforma' }).click();
  await expect(page).toHaveURL(/\/dashboard$/, { timeout: 20_000 });
  await expect(page.getByRole('link', { name: 'Panel Institucional', exact: true })).toBeVisible();
};

/** Devuelve el sidebar principal para acotar los selectores de navegación. */
export const sidebar = (page: Page) => page.locator('#app-sidebar');

/** Navega con un enlace visible del menú lateral. */
export const openSidebarLink = async (page: Page, name: string): Promise<void> => {
  await sidebar(page).getByRole('link', { name, exact: true }).click();
};
