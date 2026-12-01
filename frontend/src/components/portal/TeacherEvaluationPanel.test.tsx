import { describe, expect, it } from 'vitest';
import { renderToStaticMarkup } from 'react-dom/server';
import { TeacherEvaluationPanel } from './TeacherEvaluationPanel';
import type { PortalCourseDto, TeacherEvaluationDto } from '../../services/portalService';

const course: PortalCourseDto = {
  periodCode: '2026-II',
  courseCode: 'MAT-101',
  courseName: 'Matemática I',
  sectionCode: 'A',
  sectionId: 1,
  teacherName: 'Carlos Santana',
  credits: 4,
  status: 'MATRICULADO',
  actaStatus: 'ABIERTA',
  average: 15,
  approved: null,
  present: 3,
  absent: 1,
  late: 0,
  grades: [],
};

const evaluation: TeacherEvaluationDto = {
  id: 1,
  sectionId: 1,
  courseCode: 'MAT-101',
  courseName: 'Matemática I',
  sectionCode: 'A',
  teacherName: 'Carlos Santana',
  clarity: 5,
  mastery: 4,
  methodology: 4,
  treatment: 5,
  punctuality: 3,
  average: 4.2,
  comment: 'Buen curso',
  evaluatedAt: '2026-11-26T10:00:00',
};

describe('TeacherEvaluationPanel', () => {
  it('invita a evaluar un curso pendiente', () => {
    const html = renderToStaticMarkup(
      <TeacherEvaluationPanel
        courses={[course]}
        evaluations={[]}
        savingSectionId={null}
        onSave={async () => null}
      />
    );

    expect(html).toContain('Carlos Santana');
    expect(html).toContain('Pendiente de evaluar');
    expect(html).toContain('Evaluar docente');
  });

  it('muestra la evaluación registrada', () => {
    const html = renderToStaticMarkup(
      <TeacherEvaluationPanel
        courses={[course]}
        evaluations={[evaluation]}
        savingSectionId={null}
        onSave={async () => null}
      />
    );

    expect(html).toContain('4.20 / 5');
    expect(html).toContain('Buen curso');
    expect(html).toContain('Actualizar evaluación');
  });
});
