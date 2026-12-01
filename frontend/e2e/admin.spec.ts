import { expect, test } from '@playwright/test';
import { DEMO_USERS, expectNoRuntimeErrors, login, openSidebarLink, sidebar } from './helpers';

test('el administrador recorre los módulos institucionales sin errores', async ({ page }) => {
  const runtime = expectNoRuntimeErrors(page);
  await page.setViewportSize({ width: 1440, height: 900 });

  await login(page, DEMO_USERS.admin.username, DEMO_USERS.admin.password);
  await expect(page.getByText('Indicadores institucionales', { exact: true })).toBeVisible();

  for (const label of [
    'Panel Institucional',
    'Módulo Universidad',
    'Estructura Académica',
    'Claustro Docente',
    'Padrón Estudiantil',
    'Roles y Permisos',
    'Bitácora de Auditoría',
  ]) {
    await expect(sidebar(page).getByRole('link', { name: label, exact: true })).toBeVisible();
  }

  await openSidebarLink(page, 'Roles y Permisos');
  await expect(page).toHaveURL(/\/roles$/);
  await expect(page.getByRole('heading', { level: 1, name: 'Roles y permisos' })).toBeVisible();
  await expect(page.getByRole('tab', { name: /^Roles/ })).toBeVisible();
  await expect(page.getByRole('tab', { name: /^Permisos/ })).toBeVisible();
  await expect(page.getByRole('region', { name: 'Tabla de datos' }).first()).toBeVisible();

  const horizontalOverflow = await page.evaluate(
    () => document.documentElement.scrollWidth - document.documentElement.clientWidth
  );
  expect(horizontalOverflow, 'La página de roles no debe desbordar horizontalmente a 1440px').toBeLessThanOrEqual(1);

  await openSidebarLink(page, 'Bitácora de Auditoría');
  await expect(page).toHaveURL(/\/audit$/);
  await expect(
    page.getByRole('heading', { level: 1, name: 'Bitácora de Auditoría Transaccional' })
  ).toBeVisible();
  await expect(page.getByRole('searchbox', { name: 'Buscar en la bitácora' })).toBeVisible();
  await expect(page.getByRole('region', { name: 'Bitácora de auditoría' })).toBeVisible();

  await openSidebarLink(page, 'Padrón Estudiantil');
  await expect(page).toHaveURL(/\/students$/);
  await expect(
    page.getByRole('heading', { level: 1, name: 'Padrón de Estudiantes & Expedientes Académicos' })
  ).toBeVisible();
  await expect(page.getByRole('region', { name: 'Tabla de datos' }).first()).toBeVisible();

  await openSidebarLink(page, 'Claustro Docente');
  await expect(page).toHaveURL(/\/teachers$/);
  await expect(
    page.getByRole('heading', { level: 1, name: 'Directorio de Docentes & Carga Lectiva' })
  ).toBeVisible();
  await expect(page.getByRole('region', { name: 'Tabla de datos' }).first()).toBeVisible();

  await openSidebarLink(page, 'Panel Institucional');
  await expect(page).toHaveURL(/\/dashboard$/);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();

  runtime.assertClean();
});
