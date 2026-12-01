import { describe, expect, it } from 'vitest';
import { renderToStaticMarkup } from 'react-dom/server';
import type { ComponentProps } from 'react';
import { GradebookPanel } from './GradebookPanel';
import type { GradebookEvaluation, GradebookRow } from './GradebookPanel';

const evaluations: GradebookEvaluation[] = [
  {
    id: 1,
    name: 'Práctica 1',
    type: 'PRACTICA',
    weight: 40,
    maxScore: 20,
    published: true,
    date: '2026-05-10',
  },
  {
    id: 2,
    name: 'Examen final',
    type: 'FINAL',
    weight: 60,
    maxScore: 20,
    published: false,
  },
];

const rows: GradebookRow[] = [
  {
    studentId: 1,
    studentCode: '2026-0001',
    studentName: 'Lucía Vega',
    email: 'lucia.vega@unintep.edu.pe',
    cells: {
      '1': { score: 18, observation: null },
      '2': { score: 17, observation: 'Buen desempeño' },
    },
    average: 17.4,
    approved: true,
    gradedCount: 2,
  },
  {
    studentId: 2,
    studentCode: '2026-0002',
    studentName: 'Luis Gómez',
    cells: {
      '1': { score: 8, observation: null },
      '2': { score: 12, observation: null },
    },
    average: 10.4,
    approved: false,
    gradedCount: 2,
  },
  {
    studentId: 3,
    studentCode: '2026-0003',
    studentName: 'Ana Torres',
    cells: {
      '1': { score: null, observation: null },
      '2': { score: null, observation: null },
    },
    average: null,
    approved: null,
    gradedCount: 0,
  },
];

const noop = () => undefined;

const renderPanel = (overrides: Partial<ComponentProps<typeof GradebookPanel>> = {}) => (
  renderToStaticMarkup(
    <GradebookPanel
      evaluations={evaluations}
      rows={rows}
      onScoreChange={noop}
      onSave={noop}
      onExportCsv={noop}
      {...overrides}
    />
  )
);

describe('GradebookPanel', () => {
  it('renderiza el título, estudiantes, notas, promedios y estados', () => {
    const html = renderPanel();

    expect(html).toContain('Libro de notas consolidado');
    expect(html).toContain('Lucía Vega');
    expect(html).toContain('Luis Gómez');
    expect(html).toContain('Ana Torres');
    expect(html).toContain('2026-0001');
    expect(html).toContain('Práctica 1');
    expect(html).toContain('Examen final');
    expect(html).toContain('type="number"');
    expect(html).toContain('value="18"');
    expect(html).toContain('value="17"');
    expect(html).toContain('17,4');
    expect(html).toContain('10,4');
    expect(html).toContain('Aprobado');
    expect(html).toContain('Desaprobado');
    expect(html).toContain('Pendiente');
    expect(html).toContain('Publicada');
    expect(html).toContain('Oculta');
    expect(html).toContain('3 estudiantes');
    expect(html).toContain('2 evaluaciones');
    expect(html).toContain('Peso evaluado 100%');
    expect(html).toContain('Exportar CSV');
  });

  it('muestra el esqueleto de carga sin renderizar la tabla', () => {
    const html = renderPanel({ loading: true });

    expect(html).toContain('Cargando libro de notas…');
    expect(html).toContain('aria-busy="true"');
    expect(html).toContain('Cargando…');
    expect(html).not.toContain('gradebook-table');
    expect(html).not.toContain('Lucía Vega');
  });

  it('muestra el estado vacío cuando no hay evaluaciones configuradas', () => {
    const html = renderPanel({ evaluations: [] });

    expect(html).toContain('Sin evaluaciones configuradas');
    expect(html).toContain('Crea al menos una evaluación');
  });

  it('muestra el estado vacío cuando la sección no tiene estudiantes', () => {
    const html = renderPanel({ rows: [] });

    expect(html).toContain('Sin estudiantes en la sección');
    expect(html).toContain('Cuando la sección tenga estudiantes matriculados');
  });

  it('en modo solo lectura deshabilita los inputs y muestra el aviso de acta cerrada', () => {
    const html = renderPanel({ readOnly: true });

    expect(html).toMatch(/<input[^>]*disabled/);
    expect(html).toContain('Acta cerrada.');
    expect(html).toContain('El libro de notas está en solo lectura');
    expect(html).toContain('Solo lectura');
    expect(html).toContain('El acta está cerrada');
  });

  it('marca las evaluaciones no publicadas como ocultas', () => {
    const html = renderPanel();

    expect(html).toContain('Oculta');
    expect(html).toContain('Evaluación oculta');
    expect(html).toContain('evaluación no publicada');
    expect(html).toContain('is-hidden-eval');
  });

  it('muestra un estado vacío cuando la búsqueda no tiene coincidencias', () => {
    const html = renderPanel({ query: 'inexistente', onQueryChange: noop });

    expect(html).toContain('Sin coincidencias');
    expect(html).toContain('Prueba con otro nombre, código o correo');
    expect(html).toContain('0 de 3 estudiantes');
    expect(html).not.toContain('Lucía Vega');
  });
});
