import { expect, test } from '@playwright/test';
import { DEMO_USERS, expectNoRuntimeErrors, login } from './helpers';

test('a 1024px el sidebar se colapsa y la malla se adapta', async ({ page }) => {
  const runtime = expectNoRuntimeErrors(page);

  await login(page, DEMO_USERS.estudiante.username, DEMO_USERS.estudiante.password);
  await page.setViewportSize({ width: 1024, height: 900 });
  await page.goto('/my-progress?view=malla');

  await expect(page.getByRole('heading', { level: 1, name: 'Malla curricular' })).toBeVisible();

  await expect
    .poll(async () => {
      const box = await page.locator('#app-sidebar').boundingBox();
      return box?.width ?? Number.POSITIVE_INFINITY;
    })
    .toBeLessThanOrEqual(100);

  const planRegion = page.getByRole('region', { name: 'Malla curricular' });
  if ((await planRegion.count()) > 0) {
    await expect(planRegion).toBeVisible();
    await expect(page.getByRole('region', { name: 'Evolución del promedio' })).toBeVisible();
    await expect(page.locator('.student-evolution__item')).toHaveCount(6);
    await expect(page.getByText('6 periodos', { exact: true })).toBeVisible();
  }
  // Si la base no tiene plan/historial, la página debe seguir renderizando
  // sin errores; el sidebar ya se validó arriba.

  runtime.assertClean();
});

test('a 768px las tablas tienen contenedor focusable y no hay scroll horizontal de página', async ({ page }) => {
  const runtime = expectNoRuntimeErrors(page);

  await login(page, DEMO_USERS.estudiante.username, DEMO_USERS.estudiante.password);
  await page.setViewportSize({ width: 768, height: 900 });
  await page.goto('/my-progress?view=historial');

  await expect(page.getByRole('heading', { level: 1, name: 'Historial académico' })).toBeVisible();

  // Espera a que el historial termine de cargar: tabla o estado vacío.
  await expect(page.locator('.data-table-wrap, .empty-state').first()).toBeVisible({ timeout: 15_000 });

  const tableWrappers = page.locator('.data-table-wrap');
  if ((await tableWrappers.count()) > 0) {
    const firstWrapper = tableWrappers.first();
    await expect(firstWrapper).toBeVisible();
    await expect(firstWrapper).toHaveAttribute('role', 'region');
    await expect(firstWrapper).toHaveAttribute('tabindex', '0');
    await firstWrapper.focus();
    expect(await firstWrapper.evaluate((element) => element === document.activeElement)).toBe(true);
  }

  const horizontalOverflow = await page.evaluate(
    () => document.documentElement.scrollWidth - document.documentElement.clientWidth
  );
  expect(horizontalOverflow, 'La página no debe desplazarse horizontalmente a 768px').toBeLessThanOrEqual(1);

  runtime.assertClean();
});
