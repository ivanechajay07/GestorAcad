import { describe, expect, it } from 'vitest';
import { renderToStaticMarkup } from 'react-dom/server';
import { StudentServicesPanel } from './StudentServicesPanel';
import type { PortalCourseDto } from '../../services/portalService';
import type { StudentRequestDto } from '../../services/requestService';

const course: PortalCourseDto = {
  periodCode: '2026-II',
  courseCode: 'MAT-101',
  courseName: 'Matemática I',
  sectionCode: 'A',
  sectionId: 1,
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

const request: StudentRequestDto = {
  id: 1,
  studentId: 1,
  studentCode: '2023-010482',
  studentName: 'Lucía Vega Cárdenas',
  sectionId: 1,
  courseCode: 'MAT-101',
  courseName: 'Matemática I',
  sectionCode: 'A',
  type: 'CAMBIO_SECCION',
  reason: 'Cambio de horario por motivos laborales.',
  status: 'PENDIENTE',
  createdAt: '2026-11-26T10:00:00',
};

describe('StudentServicesPanel', () => {
  it('muestra constancias y solicitudes del estudiante', () => {
    const html = renderToStaticMarkup(
      <StudentServicesPanel
        requests={[request]}
        courses={[course]}
        loading={false}
        downloading={false}
        cancelingId={null}
        onDownloadEnrollment={() => undefined}
        onCancel={() => undefined}
        onCreateRequest={async () => null}
        evaluations={[]}
        evaluationsLoading={false}
        savingEvaluationSectionId={null}
        onSaveEvaluation={async () => null}
        account={null}
        accountLoading={false}
      />
    );

    expect(html).toContain('Constancia de matrícula');
    expect(html).toContain('Descargar PDF');
    expect(html).toContain('Solicitudes');
    expect(html).toContain('Cambio de sección');
    expect(html).toContain('Pendiente');
    expect(html).toContain('Cancelar solicitud');
  });

  it('muestra un estado vacío sin solicitudes', () => {
    const html = renderToStaticMarkup(
      <StudentServicesPanel
        requests={[]}
        courses={[course]}
        loading={false}
        downloading={false}
        cancelingId={null}
        onDownloadEnrollment={() => undefined}
        onCancel={() => undefined}
        onCreateRequest={async () => null}
        evaluations={[]}
        evaluationsLoading={false}
        savingEvaluationSectionId={null}
        onSaveEvaluation={async () => null}
        account={null}
        accountLoading={false}
      />
    );

    expect(html).toContain('Sin solicitudes registradas');
  });
});
