import { expect, test } from '@playwright/test';
import { DEMO_USERS, expectNoRuntimeErrors, login } from './helpers';

test.describe('Autenticación', () => {
  for (const [role, credentials] of Object.entries(DEMO_USERS)) {
    test(`inicia sesión como ${role} y llega al panel`, async ({ page }) => {
      const runtime = expectNoRuntimeErrors(page);

      await login(page, credentials.username, credentials.password);

      await expect(page).toHaveURL(/\/dashboard$/);
      await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
      await expect(page.getByRole('link', { name: 'Panel Institucional', exact: true })).toBeVisible();

      runtime.assertClean();
    });
  }

  test('rechaza credenciales inválidas sin navegar', async ({ page }) => {
    const runtime = expectNoRuntimeErrors(page);
    runtime.allowUrl(/\/api\/v1\/auth\/login(?:[?#]|$)/);

    await page.goto('/login');
    await page.getByLabel('Usuario o correo institucional').fill('usuario_e2e_inexistente');
    await page.getByLabel('Contraseña', { exact: true }).fill('clave-incorrecta-e2e');
    await page.getByRole('button', { name: 'Ingresar a la plataforma' }).click();

    await expect(page.getByRole('alert')).toBeVisible();
    await expect(page.getByRole('alert')).toContainText(/Credenciales inválidas/i);
    await expect(page).toHaveURL(/\/login$/);
    await expect(page.getByRole('heading', { name: 'Iniciar sesión', exact: true })).toBeVisible();

    runtime.assertClean();
  });
});
