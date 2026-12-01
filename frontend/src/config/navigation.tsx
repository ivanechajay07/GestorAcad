import React from 'react';
import {
  BarChart3,
  BookOpen,
  Building2,
  CalendarDays,
  CalendarRange,
  CheckCheck,
  ClipboardCheck,
  ClipboardList,
  FileText,
  GraduationCap,
  History,
  Inbox,
  Layers,
  LayoutDashboard,
  LayoutGrid,
  ShieldCheck,
  Sparkles,
  Users,
} from 'lucide-react';

export interface NavItem {
  to: string;
  label: string;
  icon: React.ReactNode;
  badge?: string;
  permission?: string;
  anyPermission?: string[];
  roles?: string[];
  children?: NavChild[];
}

export interface NavChild {
  view: string;
  label: string;
  icon?: React.ReactNode;
  group?: string;
}

export interface NavSection {
  title: string;
  items: NavItem[];
}

/**
 * Navegación única del sistema.
 * La usan el sidebar y el buscador global para no duplicar reglas de acceso.
 */
export const NAV_SECTIONS: NavSection[] = [
  {
    title: 'Portal Académico',
    items: [
      { to: '/dashboard', label: 'Panel Institucional', icon: <LayoutDashboard size={18} /> },
      {
        to: '/my-progress',
        label: 'Mi avance académico',
        icon: <GraduationCap size={18} />,
        roles: ['ROLE_ESTUDIANTE'],
        children: [
          { view: 'resumen', label: 'Resumen', group: 'General', icon: <LayoutDashboard size={15} /> },
          { view: 'cursos', label: 'Cursos', group: 'General', icon: <BookOpen size={15} /> },
          { view: 'trabajo', label: 'Trabajo del curso', group: 'Actividad', icon: <ClipboardList size={15} /> },
          { view: 'bandeja', label: 'Bandeja', group: 'Actividad', icon: <Inbox size={15} /> },
          { view: 'servicios', label: 'Servicios', group: 'Actividad', icon: <FileText size={15} /> },
          { view: 'horario', label: 'Horario semanal', group: 'Planificación', icon: <CalendarDays size={15} /> },
          { view: 'evaluaciones', label: 'Calendario de evaluaciones', group: 'Planificación', icon: <ClipboardCheck size={15} /> },
          { view: 'calendario', label: 'Calendario', group: 'Planificación', icon: <CalendarRange size={15} /> },
          { view: 'malla', label: 'Malla curricular', group: 'Trayectoria', icon: <Layers size={15} /> },
          { view: 'historial', label: 'Historial académico', group: 'Trayectoria', icon: <History size={15} /> },
        ],
      },
      {
        to: '/my-sections',
        label: 'Mis secciones',
        icon: <BookOpen size={18} />,
        roles: ['ROLE_DOCENTE'],
        children: [
          { view: 'sections', label: 'Panel', group: 'Gestión', icon: <LayoutGrid size={15} /> },
          { view: 'schedule', label: 'Horario semanal', group: 'Planificación', icon: <CalendarDays size={15} /> },
          { view: 'calendar', label: 'Calendario', group: 'Planificación', icon: <CalendarRange size={15} /> },
          { view: 'reports', label: 'Reportes', group: 'Análisis', icon: <BarChart3 size={15} /> },
        ],
      },
      { to: '/assistant', label: 'Asistente académico', icon: <Sparkles size={18} /> },
    ],
  },
  {
    title: 'Gestión Académica',
    items: [
      {
        to: '/university',
        label: 'Módulo Universidad',
        icon: <Building2 size={18} />,
        permission: 'UNIVERSIDAD_VIEW',
      },
      {
        to: '/academic',
        label: 'Estructura Académica',
        icon: <Layers size={18} />,
        anyPermission: ['PERIODO_VIEW', 'CURSO_VIEW', 'PLAN_VIEW', 'SECCION_VIEW', 'MATRICULA_VIEW'],
      },
      {
        to: '/evaluation',
        label: 'Evaluación Académica',
        icon: <ClipboardCheck size={18} />,
        anyPermission: ['EVALUACION_VIEW', 'NOTA_VIEW', 'ASISTENCIA_VIEW', 'ACTA_VIEW'],
      },
      {
        to: '/teachers',
        label: 'Claustro Docente',
        icon: <GraduationCap size={18} />,
        permission: 'DOCENTE_VIEW',
      },
      {
        to: '/students',
        label: 'Padrón Estudiantil',
        icon: <Users size={18} />,
        permission: 'ESTUDIANTE_VIEW',
      },
      {
        to: '/requests',
        label: 'Solicitudes Académicas',
        icon: <Inbox size={18} />,
        roles: ['ROLE_UNIVERSIDAD'],
      },
      {
        to: '/approvals',
        label: 'Aprobaciones Docentes',
        icon: <CheckCheck size={18} />,
        roles: ['ROLE_UNIVERSIDAD'],
      },
    ],
  },
  {
    title: 'Administración y Seguridad',
    items: [
      {
        to: '/users',
        label: 'Usuarios del Sistema',
        icon: <Users size={18} />,
        permission: 'USUARIO_VIEW',
      },
      {
        to: '/roles',
        label: 'Roles y Permisos',
        icon: <ShieldCheck size={18} />,
        permission: 'ROL_VIEW',
      },
      {
        to: '/audit',
        label: 'Bitácora de Auditoría',
        icon: <FileText size={18} />,
        permission: 'AUDITORIA_VIEW',
      },
    ],
  },
];
