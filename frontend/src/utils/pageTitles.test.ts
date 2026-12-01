import { describe, expect, it } from 'vitest';
import { resolvePageTitle } from './pageTitles';

describe('pageTitles', () => {
  it('resuelve el título desde la navegación principal', () => {
    expect(resolvePageTitle('/students')).toBe('Padrón Estudiantil');
    expect(resolvePageTitle('/evaluation')).toBe('Evaluación Académica');
  });

  it('resuelve las subvistas del portal estudiantil', () => {
    expect(resolvePageTitle('/my-progress', '?view=cursos')).toBe('Cursos');
    expect(resolvePageTitle('/my-progress', '?view=evaluaciones')).toBe('Calendario de evaluaciones');
    expect(resolvePageTitle('/my-progress')).toBe('Resumen');
  });

  it('resuelve las subvistas del portal docente', () => {
    expect(resolvePageTitle('/my-sections', '?view=reports')).toBe('Reportes');
    expect(resolvePageTitle('/my-sections/12')).toBe('Detalle de sección');
  });

  it('usa un título de respaldo para rutas desconocidas', () => {
    expect(resolvePageTitle('/ruta-inexistente')).toBe('Página no encontrada');
  });
});
