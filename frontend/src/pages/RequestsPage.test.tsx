import { act } from 'react';
import { createRoot, type Root } from 'react-dom/client';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ToastProvider } from '../contexts/ToastContext';
import { RequestsPage } from './RequestsPage';
import type { StudentRequestDto } from '../services/requestService';
import type { SectionDto } from '../services/academicService';

const mocks = vi.hoisted(() => ({
  getAllRequests: vi.fn(),
  resolveRequest: vi.fn(),
  getSections: vi.fn(),
}));

vi.mock('../services/requestService', () => ({
  requestService: {
    getAllRequests: mocks.getAllRequests,
    resolveRequest: mocks.resolveRequest,
  },
}));

vi.mock('../services/academicService', () => ({
  academicService: {
    getSections: mocks.getSections,
  },
}));

const request: StudentRequestDto = {
  id: 7,
  studentId: 1,
  studentCode: '2023-010482',
  studentName: 'Lucía Vega Cárdenas',
  sectionId: 10,
  periodCode: '2026-II',
  courseCode: 'MAT-101',
  courseName: 'Matemática I',
  sectionCode: 'A',
  type: 'CAMBIO_SECCION',
  reason: 'Cambio de horario por motivos laborales.',
  status: 'PENDIENTE',
  createdAt: '2026-11-26T10:00:00',
};

const sections: SectionDto[] = [
  {
    id: 10,
    periodId: 1,
    periodCode: '2026-II',
    courseId: 1,
    courseCode: 'MAT-101',
    courseName: 'Matemática I',
    teacherId: 1,
    teacherName: 'Ana Pérez',
    code: 'A',
    capacity: 30,
    enrolledCount: 30,
    available: 0,
    active: true,
  },
  {
    id: 11,
    periodId: 1,
    periodCode: '2026-II',
    courseId: 1,
    courseCode: 'MAT-101',
    courseName: 'Matemática I',
    teacherId: 2,
    teacherName: 'Luis Rojas',
    code: 'B',
    capacity: 30,
    enrolledCount: 25,
    available: 5,
    active: true,
  },
  {
    id: 12,
    periodId: 1,
    periodCode: '2026-II',
    courseId: 2,
    courseCode: 'FIS-101',
    courseName: 'Física I',
    teacherId: 3,
    teacherName: 'Rosa Díaz',
    code: 'A',
    capacity: 25,
    enrolledCount: 20,
    available: 5,
    active: true,
  },
];

const findButton = (label: string): HTMLButtonElement | undefined =>
  Array.from(document.querySelectorAll('button')).find(
    (button) => button.textContent?.trim() === label
  );

describe('RequestsPage', () => {
  let container: HTMLDivElement;
  let root: Root;

  beforeEach(() => {
    (globalThis as { IS_REACT_ACT_ENVIRONMENT?: boolean }).IS_REACT_ACT_ENVIRONMENT = true;
    container = document.createElement('div');
    document.body.appendChild(container);
    root = createRoot(container);

    mocks.getAllRequests.mockResolvedValue({ success: true, data: [request] });
    mocks.getSections.mockResolvedValue({ success: true, data: sections });
    mocks.resolveRequest.mockResolvedValue({
      success: true,
      data: { ...request, status: 'APROBADA', targetSectionId: 11, targetSectionCode: 'B' },
    });
  });

  afterEach(() => {
    act(() => root.unmount());
    container.remove();
  });

  const renderPage = async () => {
    await act(async () => {
      root.render(
        <MemoryRouter>
          <ToastProvider>
            <RequestsPage />
          </ToastProvider>
        </MemoryRouter>
      );
    });
  };

  const openRequest = async (action = 'Resolver') => {
    const resolver = findButton(action);
    expect(resolver).toBeTruthy();
    await act(async () => {
      resolver?.click();
    });
  };

  it('muestra el selector de sección destino para CAMBIO_SECCION', async () => {
    await renderPage();
    await openRequest();

    const trigger = document.querySelector<HTMLButtonElement>('#request-target-section');
    expect(trigger).toBeTruthy();

    const nativeSelect = trigger
      ?.closest('.searchable-select-native')
      ?.querySelector<HTMLSelectElement>('select');
    const optionValues = Array.from(nativeSelect?.options ?? []).map((option) => option.value);

    expect(optionValues).toContain('11');
    expect(optionValues).not.toContain('10');
    expect(optionValues).not.toContain('12');
    expect(document.body.textContent).toContain('MAT-101-B');
    expect(document.body.textContent).toContain('5 cupos disponibles');
  });

  it('no aprueba un cambio de sección sin sección destino', async () => {
    await renderPage();
    await openRequest();

    const confirm = findButton('Confirmar aprobación');
    expect(confirm).toBeTruthy();
    await act(async () => {
      confirm?.click();
    });

    expect(mocks.resolveRequest).not.toHaveBeenCalled();
    expect(document.body.textContent).toContain(
      'Selecciona la sección destino para aprobar la solicitud.'
    );
  });

  it('bloquea la aprobación cuando no hay secciones alternativas', async () => {
    mocks.getSections.mockResolvedValue({ success: true, data: [sections[0]] });
    await renderPage();
    await openRequest();

    const confirm = findButton('Confirmar aprobación');
    expect(confirm?.disabled).toBe(true);
    expect(document.body.textContent).toContain('No hay secciones alternativas activas');
    expect(document.querySelector('#request-target-section')).toBeNull();
  });

  it('muestra la sección destino en una solicitud ya resuelta', async () => {
    mocks.getAllRequests.mockResolvedValue({
      success: true,
      data: [{ ...request, status: 'APROBADA', targetSectionCode: 'B' }],
    });
    await renderPage();
    await openRequest('Ver detalle');

    expect(document.body.textContent).toContain('Sección destino: B');
  });
});
