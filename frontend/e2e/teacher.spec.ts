import { expect, test } from '@playwright/test';
import { DEMO_USERS, expectNoRuntimeErrors, login, openSidebarLink } from './helpers';

test('el docente revisa notas y acta de su sección sin ejecutar acciones de cierre', async ({ page }) => {
  const runtime = expectNoRuntimeErrors(page);

  await login(page, DEMO_USERS.docente.username, DEMO_USERS.docente.password);
  await openSidebarLink(page, 'Mis secciones');

  await expect(page).toHaveURL(/\/my-sections$/);
  await expect(page.getByRole('heading', { level: 1, name: 'Mis secciones' })).toBeVisible();

  const sectionCard = page.getByRole('article').filter({ hasText: 'MAT-101' }).first();
  await expect(sectionCard).toBeVisible();
  await expect(sectionCard).toContainText('MAT-101');
  await expect(sectionCard).toContainText('Sección A');

  await sectionCard.getByRole('button', { name: 'Notas de MAT-101-A', exact: true }).click();

  await expect(page).toHaveURL(/\/my-sections\/\d+\?tab=grades$/);
  await expect(page.getByRole('heading', { level: 1, name: 'MAT-101-A' })).toBeVisible();
  await expect(page.getByRole('tab', { name: 'Notas', exact: true })).toHaveAttribute(
    'aria-selected',
    'true'
  );

  const evaluationSelect = page.getByRole('button', { name: /^Evaluación:\s/ });
  await expect(evaluationSelect).toBeVisible();
  await evaluationSelect.click();
  const evaluationOptions = page.getByRole('listbox', { name: 'Evaluación' }).getByRole('option');
  await expect(evaluationOptions.first()).toBeVisible();
  expect(await evaluationOptions.count()).toBeGreaterThan(1);
  await page.keyboard.press('Escape');
  await expect(page.getByRole('listbox', { name: 'Evaluación' })).toBeHidden();

  await expect(page.getByRole('region', { name: 'Tabla de datos' })).toBeVisible();
  await expect(page.getByRole('columnheader', { name: 'Estudiante' })).toBeVisible();
  await expect(page.getByRole('columnheader', { name: /^Nota/ })).toBeVisible();

  await page.getByRole('tab', { name: 'Acta', exact: true }).click();
  await expect(page.getByRole('heading', { name: 'Acta de evaluación' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'PDF', exact: true })).toBeVisible();

  runtime.assertClean();
});
