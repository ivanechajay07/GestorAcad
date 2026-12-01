import { describe, expect, it } from 'vitest';
import { renderToStaticMarkup } from 'react-dom/server';
import { StudentCourseworkPanel } from './StudentCourseworkPanel';
import type { PortalCourseworkDto } from '../../services/portalService';

const coursework = (): PortalCourseworkDto => ({
  materials: [
    {
      id: 1,
      sectionId: 1,
      courseCode: 'MAT-101',
      courseName: 'Matemática I',
      sectionCode: 'A',
      title: 'Diapositivas semana 5',
      description: 'Repaso de límites y continuidad.',
      link: 'https://drive.google.com/archivo',
      publishedBy: 'carlos',
      publishedAt: '2026-11-26T10:00:00',
    },
  ],
  tasks: [
    {
      id: 2,
      sectionId: 1,
      courseCode: 'MAT-101',
      courseName: 'Matemática I',
      sectionCode: 'A',
      title: 'Práctica calificada 2',
      instructions: 'Resolver los ejercicios del capítulo 4.',
      dueDate: '2026-12-03',
      maxScore: 20,
      publishedBy: 'carlos',
      publishedAt: '2026-11-26T10:00:00',
      submissionCount: 0,
      submission: null,
    },
    {
      id: 3,
      sectionId: 1,
      courseCode: 'MAT-101',
      courseName: 'Matemática I',
      sectionCode: 'A',
      title: 'Informe de laboratorio',
      instructions: 'Presentar el informe en PDF.',
      dueDate: '2026-11-20',
      maxScore: 20,
      publishedBy: 'carlos',
      publishedAt: '2026-11-10T10:00:00',
      submissionCount: 1,
      submission: {
        id: 10,
        taskId: 3,
        studentId: 1,
        studentCode: '2023-010482',
        studentName: 'Lucía Vega Cárdenas',
        content: 'Informe desarrollado',
        submittedAt: '2026-11-22T09:00:00',
        late: true,
        score: 17,
        feedback: 'Buen análisis, mejorar la conclusión.',
      },
    },
  ],
});

describe('StudentCourseworkPanel', () => {
  it('lista materiales, tareas pendientes y tareas calificadas', () => {
    const html = renderToStaticMarkup(
      <StudentCourseworkPanel coursework={coursework()} onSubmit={() => undefined} />
    );

    expect(html).toContain('Diapositivas semana 5');
    expect(html).toContain('Abrir');
    expect(html).toContain('Práctica calificada 2');
    expect(html).toContain('Entregar tarea');
    expect(html).toContain('Informe de laboratorio');
    expect(html).toContain('Calificada');
    expect(html).toContain('17 / 20');
    expect(html).toContain('Buen análisis, mejorar la conclusión.');
    expect(html).toContain('Entrega registrada después de la fecha límite.');
  });

  it('muestra un estado vacío sin materiales ni tareas', () => {
    const html = renderToStaticMarkup(
      <StudentCourseworkPanel coursework={{ materials: [], tasks: [] }} />
    );
    expect(html).toContain('Sin materiales ni tareas');
  });
});
