import { NAV_SECTIONS } from '../config/navigation';

export const STUDENT_VIEW_TITLES = {
  resumen: 'Resumen',
  cursos: 'Cursos',
  trabajo: 'Trabajo del curso',
  bandeja: 'Bandeja',
  servicios: 'Servicios',
  horario: 'Horario',
  evaluaciones: 'Calendario de evaluaciones',
  calendario: 'Calendario',
  malla: 'Malla curricular',
  historial: 'Historial académico',
} as const;

export const TEACHER_VIEW_TITLES = {
  sections: 'Mis secciones',
  schedule: 'Horario semanal',
  calendar: 'Calendario académico',
  reports: 'Reportes',
} as const;

const EXTRA_ROUTE_TITLES: Record<string, string> = {
  '/login': 'Iniciar sesión',
  '/profile': 'Mi perfil',
};

const NOT_FOUND_TITLE = 'Página no encontrada';

const navItems = NAV_SECTIONS.flatMap((section) => section.items);

const findNavItem = (pathname: string) =>
  navItems
    .filter((item) => pathname === item.to || pathname.startsWith(`${item.to}/`))
    .sort((a, b) => b.to.length - a.to.length)[0];

/**
 * Resuelve un título legible a partir de la ruta y, cuando aplica,
 * de la subvista activa en los portales docente y estudiantil.
 */
export const resolvePageTitle = (pathname: string, search = ''): string => {
  const normalizedPath = pathname.replace(/\/+$/, '') || '/';

  if (normalizedPath === '/my-progress') {
    const view = new URLSearchParams(search).get('view') ?? 'resumen';
    return STUDENT_VIEW_TITLES[view as keyof typeof STUDENT_VIEW_TITLES] ?? 'Mi avance académico';
  }

  if (normalizedPath.startsWith('/my-progress/')) {
    return 'Mi avance académico';
  }

  if (normalizedPath === '/my-sections') {
    const view = new URLSearchParams(search).get('view') ?? 'sections';
    return TEACHER_VIEW_TITLES[view as keyof typeof TEACHER_VIEW_TITLES] ?? 'Mis secciones';
  }

  if (normalizedPath.startsWith('/my-sections/')) {
    return 'Detalle de sección';
  }

  return EXTRA_ROUTE_TITLES[normalizedPath] ?? findNavItem(normalizedPath)?.label ?? NOT_FOUND_TITLE;
};
