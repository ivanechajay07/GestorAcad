import { describe, expect, it } from 'vitest';
import { renderToStaticMarkup } from 'react-dom/server';
import { StudentAnnouncementsPanel } from './StudentAnnouncementsPanel';
import type { PortalAnnouncementDto } from '../../services/portalService';

const announcement = (overrides: Partial<PortalAnnouncementDto> = {}): PortalAnnouncementDto => ({
  id: 1,
  sectionId: 1,
  courseCode: 'MAT-101',
  courseName: 'Matemática I',
  sectionCode: 'A',
  title: 'Examen parcial',
  message: 'El examen parcial se realizará el viernes.',
  type: 'AVISO',
  publishedBy: 'carlos',
  publishedAt: '2026-11-26T10:00:00',
  read: false,
  readCount: 0,
  recipients: 4,
  ...overrides,
});

describe('StudentAnnouncementsPanel', () => {
  it('lista comunicados con su tipo y acción de lectura', () => {
    const html = renderToStaticMarkup(
      <StudentAnnouncementsPanel
        announcements={[
          announcement(),
          announcement({ id: 2, title: 'Urgente', type: 'URGENTE', read: true }),
        ]}
        onMarkRead={() => undefined}
      />
    );

    expect(html).toContain('Examen parcial');
    expect(html).toContain('El examen parcial se realizará el viernes.');
    expect(html).toContain('Aviso');
    expect(html).toContain('Urgente');
    expect(html).toContain('Marcar como leído');
    expect(html).toContain('Leído');
    expect(html).toContain('Publicado por carlos');
  });

  it('muestra un estado vacío sin comunicados', () => {
    const html = renderToStaticMarkup(<StudentAnnouncementsPanel announcements={[]} />);
    expect(html).toContain('Sin comunicados por ahora');
  });
});
