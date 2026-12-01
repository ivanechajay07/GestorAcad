import { expect, test } from '@playwright/test';
import { DEMO_USERS, expectNoRuntimeErrors, login, openSidebarLink } from './helpers';

test('la estudiante consulta su resumen, cursos, servicios y bandeja sin enviar solicitudes', async ({ page }) => {
  const runtime = expectNoRuntimeErrors(page);

  await login(page, DEMO_USERS.estudiante.username, DEMO_USERS.estudiante.password);
  await openSidebarLink(page, 'Mi avance académico');

  await expect(page).toHaveURL(/\/my-progress$/);
  await expect(page.getByRole('heading', { level: 1, name: 'Resumen' })).toBeVisible();
  await expect(page.getByText('Tu periodo en un vistazo', { exact: true })).toBeVisible();
  await expect(page.getByText('Promedio ponderado', { exact: true }).first()).toBeVisible();

  await openSidebarLink(page, 'Cursos');
  await expect(page).toHaveURL(/view=cursos/);
  await expect(page.getByRole('heading', { level: 1, name: 'Cursos' })).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Cursos del periodo' })).toBeVisible();

  const courseCard = page.getByRole('article').filter({ hasText: 'MAT-101' }).first();
  await expect(courseCard).toBeVisible();
  await expect(courseCard.getByText('Promedio', { exact: true }).first()).toBeVisible();
  await expect(courseCard.getByText('Asistencia', { exact: true }).first()).toBeVisible();
  await expect(courseCard.getByText(/evaluaciones?/).first()).toBeVisible();

  await courseCard.getByRole('button', { name: /Ver evaluaciones de/ }).click();
  const detailDialog = page.getByRole('dialog');
  await expect(detailDialog).toBeVisible();
  await expect(detailDialog.getByText('Promedio', { exact: true }).first()).toBeVisible();
  await expect(detailDialog.getByText('Asistencia', { exact: true }).first()).toBeVisible();
  await expect(detailDialog.getByRole('heading', { name: 'Evaluaciones', exact: true })).toBeVisible();
  await detailDialog.getByRole('button', { name: 'Cerrar ventana' }).click();
  await expect(detailDialog).toBeHidden();

  await openSidebarLink(page, 'Servicios');
  await expect(page).toHaveURL(/view=servicios/);
  await expect(page.getByRole('heading', { level: 1, name: 'Servicios' })).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Trámites y gestión académica' })).toBeVisible();
  await expect(page.getByRole('region', { name: 'Servicios académicos' })).toBeVisible();

  await openSidebarLink(page, 'Bandeja');
  await expect(page).toHaveURL(/view=bandeja/);
  await expect(page.getByRole('heading', { level: 1, name: 'Bandeja' })).toBeVisible();
  await expect(page.getByRole('region', { name: 'Bandeja académica' })).toBeVisible();
  await expect(page.getByRole('tab', { name: /^Comunicados/ })).toBeVisible();
  await expect(page.getByRole('tab', { name: /^Notificaciones/ })).toBeVisible();
  await expect(page.getByRole('tab', { name: /^Mensajes/ })).toBeVisible();

  runtime.assertClean();
});
