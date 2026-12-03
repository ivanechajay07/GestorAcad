import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import {
  AlertTriangle,
  ArrowRight,
  BarChart3,
  Bell,
  BookOpen,
  CalendarDays,
  CalendarRange,
  CheckCircle2,
  ClipboardCheck,
  Clock3,
  Download,
  LayoutGrid,
  ListChecks,
  MessageSquare,
  Pencil,
  Search,
  Table2,
  UserCheck,
  Users,
} from 'lucide-react';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { EmptyState } from '../components/ui/EmptyState';
import { LoadingSpinner } from '../components/ui/LoadingSpinner';
import { LoadErrorPanel } from '../components/ui/LoadErrorPanel';
import { PageHeader } from '../components/ui/PageHeader';
import { SectionHeader } from '../components/ui/SectionHeader';
import { Select } from '../components/ui/Select';
import { StudentNotificationsPanel } from '../components/portal/StudentNotificationsPanel';
import { StudentCalendarPanel } from '../components/portal/StudentCalendarPanel';
import { StudentSchedulePanel } from '../components/portal/StudentSchedulePanel';
import { TeacherCommandPalette } from '../components/portal/TeacherCommandPalette';
import type { CommandPaletteItem } from '../components/portal/TeacherCommandPalette';
import type { StudentScheduleEntry } from '../components/portal/StudentSchedulePanel';
import { useToast } from '../contexts/ToastContext';
import { portalService } from '../services/portalService';
import type { ActaPreviewDto, TeacherPortalDto, TeacherSectionDto } from '../services/portalService';
import type { AttendanceDto } from '../services/evaluationService';
import { teacherNotificationService } from '../services/teacherNotificationService';
import type { TeacherNotificationDto } from '../services/teacherNotificationService';
import { filterTeacherSections, teacherScheduleEntries, teacherPeriods, teacherTodaySections, teacherTotals } from '../utils/teacherPortal';
import type { TeacherSectionFocus } from '../utils/teacherPortal';
import type { StudentCalendarEvent } from '../utils/studentCalendar';
import { downloadCsv } from '../utils/csv';
import { getApiErrorMessage, getApiErrorStatus } from '../utils/apiErrors';
import { TEACHER_VIEW_TITLES } from '../utils/pageTitles';

const FOCUS_LABELS: Record<TeacherSectionFocus, string> = {
  all: 'Todas las secciones',
  grading: 'Entregas por calificar',
  justifications: 'Justificaciones pendientes',
  acts: 'Actas por cerrar',
  today: 'Clases de hoy',
};

type TeacherView = 'sections' | 'schedule' | 'calendar' | 'reports';

const VIEW_KEYS: TeacherView[] = ['sections', 'schedule', 'calendar', 'reports'];

const VIEW_TITLES: Record<TeacherView, string> = TEACHER_VIEW_TITLES;

const isTeacherView = (value: string | null): value is TeacherView =>
  value !== null && VIEW_KEYS.includes(value as TeacherView);

interface TeacherReportData {
  section: TeacherSectionDto;
  preview: ActaPreviewDto | null;
  attendance: AttendanceDto[];
}

export const TeacherPortalPage: React.FC = () => {
  const toast = useToast();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const [view, setView] = useState<TeacherView>(() => {
    const query = searchParams.get('view');
    return isTeacherView(query) ? query : 'sections';
  });
  const [data, setData] = useState<TeacherPortalDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [query, setQuery] = useState('');
  const [period, setPeriod] = useState('ALL');
  const [status, setStatus] = useState('ALL');
  const [focus, setFocus] = useState<TeacherSectionFocus>('all');
  const [notifications, setNotifications] = useState<TeacherNotificationDto[]>([]);
  const [notificationsLoading, setNotificationsLoading] = useState(true);
  const [markingNotificationId, setMarkingNotificationId] = useState<number | null>(null);
  const [calendarEvents, setCalendarEvents] = useState<StudentCalendarEvent[]>([]);
  const [calendarLoading, setCalendarLoading] = useState(false);
  const [reports, setReports] = useState<TeacherReportData[]>([]);
  const [reportsLoading, setReportsLoading] = useState(false);
  const [reportPeriod, setReportPeriod] = useState('ALL');
  const [paletteOpen, setPaletteOpen] = useState(false);

  useEffect(() => {
    const query = searchParams.get('view');
    setView(isTeacherView(query) ? query : 'sections');
  }, [searchParams]);

  useEffect(() => {
    teacherNotificationService
      .getTeacherNotifications()
      .then((res) => setNotifications(res.data))
      .catch(() => toast.error('No se pudieron cargar tus notificaciones'))
      .finally(() => setNotificationsLoading(false));
  }, [toast]);

  const loadSummary = useCallback(async () => {
    setLoading(true);
    setLoadError(null);
    try {
      const response = await portalService.getTeacherSummary();
      setData(response.data);
    } catch (err) {
      if (getApiErrorStatus(err) === 404) {
        setData(null);
      } else {
        setLoadError(getApiErrorMessage(err, 'No se pudieron cargar tus secciones.'));
      }
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadSummary();
  }, [loadSummary]);

  const sections = data?.sections;
  const periods = useMemo(() => teacherPeriods(sections ?? []), [sections]);
  const totals = useMemo(() => teacherTotals(sections ?? []), [sections]);
  const todaySections = useMemo(() => teacherTodaySections(sections ?? []), [sections]);
  const scheduleEntries = useMemo<StudentScheduleEntry[]>(
    () => teacherScheduleEntries(sections ?? []),
    [sections]
  );
  const filtered = useMemo(
    () => filterTeacherSections(sections ?? [], { query, period, status }, focus),
    [sections, query, period, status, focus]
  );
  const unreadNotifications = useMemo(
    () => notifications.filter((notification) => !notification.read).length,
    [notifications]
  );

  const paletteItems = useMemo<CommandPaletteItem[]>(() => {
    const items: CommandPaletteItem[] = [
      { id: 'view-sections', label: 'Panel de secciones', group: 'Navegación', icon: <LayoutGrid size={16} />, keywords: 'inicio panel secciones' },
      { id: 'view-schedule', label: 'Horario semanal', group: 'Navegación', icon: <CalendarDays size={16} />, keywords: 'horario clases semana' },
      { id: 'view-calendar', label: 'Calendario académico', group: 'Navegación', icon: <CalendarRange size={16} />, keywords: 'calendario agenda eventos' },
      { id: 'view-reports', label: 'Reportes de la carga lectiva', group: 'Navegación', icon: <BarChart3 size={16} />, keywords: 'reportes métricas pdf' },
    ];
    for (const section of sections ?? []) {
      items.push({
        id: `section-${section.id}`,
        label: `${section.courseCode}-${section.sectionCode} · ${section.courseName}`,
        description: `Periodo ${section.periodCode} · ${section.students} estudiantes`,
        group: 'Secciones',
        icon: <BookOpen size={16} />,
        keywords: `${section.courseCode} ${section.sectionCode} ${section.courseName} ${section.periodCode}`,
        badge: section.actaStatus === 'CERRADA' ? 'Acta cerrada' : 'Acta abierta',
      });
    }
    return items;
  }, [sections]);

  useEffect(() => {
    const handlePaletteShortcut = (event: KeyboardEvent) => {
      if (!(event.ctrlKey || event.metaKey) || event.key.toLowerCase() !== 'k') return;
      if (document.querySelector('[aria-modal="true"]:not(.teacher-command-panel)')) return;
      event.preventDefault();
      event.stopImmediatePropagation();
      setPaletteOpen((current) => !current);
    };
    window.addEventListener('keydown', handlePaletteShortcut, true);
    return () => window.removeEventListener('keydown', handlePaletteShortcut, true);
  }, []);

  useEffect(() => {
    if (view !== 'calendar' || !sections || sections.length === 0) {
      setCalendarEvents([]);
      return;
    }
    let active = true;
    setCalendarLoading(true);
    Promise.all(sections.map(async (section) => {
      const [evaluationResponse, taskResponse] = await Promise.all([
        portalService.getTeacherEvaluations(section.id),
        portalService.getTeacherTasks(section.id),
      ]);
      const events: StudentCalendarEvent[] = [];
      evaluationResponse.data.forEach((evaluation, index) => {
        if (!evaluation.date) return;
        events.push({
          id: `eval-${section.id}-${evaluation.id ?? index}`,
          date: evaluation.date.slice(0, 10),
          type: 'EVALUACION',
          title: evaluation.name,
          detail: `${section.courseCode}-${section.sectionCode} · ${section.courseName} · Peso ${evaluation.weight}%`,
          link: `/my-sections/${section.id}?tab=grades`,
        });
      });
      taskResponse.data.forEach((task) => {
        events.push({
          id: `task-${task.id}`,
          date: task.dueDate.slice(0, 10),
          type: 'TAREA',
          title: task.title,
          detail: `${section.courseCode}-${section.sectionCode} · ${section.courseName}`,
          link: `/my-sections/${section.id}?tab=coursework`,
        });
      });
      return events;
    }))
      .then((groups) => {
        if (!active) return;
        setCalendarEvents(groups.flat().sort((a, b) => a.date.localeCompare(b.date) || a.title.localeCompare(b.title)));
      })
      .catch(() => {
        if (active) toast.error('No se pudo cargar el calendario docente.');
      })
      .finally(() => {
        if (active) setCalendarLoading(false);
      });
    return () => {
      active = false;
    };
  }, [view, sections, toast]);

  useEffect(() => {
    if (view !== 'reports' || !sections || sections.length === 0) {
      setReports([]);
      return;
    }
    let active = true;
    setReportsLoading(true);
    Promise.all(sections.map(async (section) => {
      try {
        const [previewResponse, attendanceResponse] = await Promise.all([
          portalService.getTeacherActaPreview(section.id),
          portalService.getTeacherAttendanceHistory(section.id),
        ]);
        return { section, preview: previewResponse.data, attendance: attendanceResponse.data };
      } catch {
        return { section, preview: null, attendance: [] };
      }
    }))
      .then((rows) => {
        if (active) setReports(rows);
      })
      .catch(() => {
        if (active) toast.error('No se pudieron cargar los reportes.');
      })
      .finally(() => {
        if (active) setReportsLoading(false);
      });
    return () => {
      active = false;
    };
  }, [view, sections, toast]);

  const reportRows = useMemo(() => reports.map(({ section, preview, attendance }) => {
    const students = preview?.students ?? [];
    const minimum = preview?.minimumGrade ?? 12;
    const averages = students
      .map((student) => student.average)
      .filter((value): value is number => value != null);
    const average = averages.length > 0
      ? Math.round((averages.reduce((sum, value) => sum + value, 0) / averages.length) * 100) / 100
      : null;
    const approved = students.filter((student) => student.approved).length;
    const attendanceByStudent = new Map<number, { attended: number; total: number }>();
    attendance.forEach((record) => {
      const current = attendanceByStudent.get(record.studentId) ?? { attended: 0, total: 0 };
      current.total += 1;
      if (record.status !== 'AUSENTE') current.attended += 1;
      attendanceByStudent.set(record.studentId, current);
    });
    const atRisk = students.filter((student) => {
      const stats = attendanceByStudent.get(student.studentId);
      const lowAttendance = Boolean(stats && stats.total > 0 && (stats.attended / stats.total) * 100 < 75);
      const lowGrade = student.average != null && student.average < minimum;
      return lowAttendance || lowGrade;
    }).length;
    const totalAttendance = Array.from(attendanceByStudent.values()).reduce(
      (totals, stats) => ({ attended: totals.attended + stats.attended, total: totals.total + stats.total }),
      { attended: 0, total: 0 }
    );
    const attendanceRate = totalAttendance.total > 0
      ? Math.round((totalAttendance.attended / totalAttendance.total) * 100)
      : null;
    return {
      section,
      students: students.length || section.students,
      average,
      approved,
      passRate: students.length > 0 ? Math.round((approved / students.length) * 100) : null,
      attendanceRate,
      atRisk,
      pending: (section.pendingSubmissions ?? 0) + (section.pendingJustifications ?? 0),
    };
  }), [reports]);
  const filteredReportRows = useMemo(
    () => (reportPeriod === 'ALL'
      ? reportRows
      : reportRows.filter((row) => row.section.periodCode === reportPeriod)),
    [reportRows, reportPeriod]
  );
  const reportTrend = useMemo(() => {
    const groups = new Map<string, {
      period: string;
      averages: number[];
      attendances: number[];
      approved: number;
      students: number;
    }>();
    reportRows.forEach((row) => {
      const entry = groups.get(row.section.periodCode) ?? {
        period: row.section.periodCode,
        averages: [],
        attendances: [],
        approved: 0,
        students: 0,
      };
      if (row.average != null) entry.averages.push(row.average);
      if (row.attendanceRate != null) entry.attendances.push(row.attendanceRate);
      entry.approved += row.approved;
      entry.students += row.students;
      groups.set(row.section.periodCode, entry);
    });
    return Array.from(groups.values())
      .sort((a, b) => a.period.localeCompare(b.period))
      .map((entry) => ({
        period: entry.period,
        average: entry.averages.length > 0
          ? Math.round((entry.averages.reduce((sum, value) => sum + value, 0) / entry.averages.length) * 100) / 100
          : null,
        attendance: entry.attendances.length > 0
          ? Math.round(entry.attendances.reduce((sum, value) => sum + value, 0) / entry.attendances.length)
          : null,
        passRate: entry.students > 0 ? Math.round((entry.approved / entry.students) * 100) : null,
      }));
  }, [reportRows]);
  const reportSummary = useMemo(() => ({
    students: filteredReportRows.reduce((sum, row) => sum + row.students, 0),
    approved: filteredReportRows.reduce((sum, row) => sum + row.approved, 0),
    average: (() => {
      const values = filteredReportRows.map((row) => row.average).filter((value): value is number => value != null);
      return values.length > 0 ? Math.round((values.reduce((sum, value) => sum + value, 0) / values.length) * 100) / 100 : null;
    })(),
    attendance: (() => {
      const values = filteredReportRows.map((row) => row.attendanceRate).filter((value): value is number => value != null);
      return values.length > 0 ? Math.round(values.reduce((sum, value) => sum + value, 0) / values.length) : null;
    })(),
  }), [filteredReportRows]);

  const exportReportsCsv = () => {
    if (filteredReportRows.length === 0) return;
    downloadCsv(
      'reportes_docente.csv',
      [
        ['Curso', 'Sección', 'Periodo', 'Estudiantes', 'Promedio', 'Aprobados', 'Aprobación', 'Asistencia', 'En riesgo', 'Pendientes'],
        ...filteredReportRows.map((row) => [
          `${row.section.courseCode} · ${row.section.courseName}`,
          row.section.sectionCode,
          row.section.periodCode,
          row.students,
          row.average ?? '',
          row.approved,
          row.passRate == null ? '' : `${row.passRate}%`,
          row.attendanceRate == null ? '' : `${row.attendanceRate}%`,
          row.atRisk,
          row.pending,
        ]),
      ]
    );
    toast.success('Reportes exportados en CSV.');
  };

  const exportCalendarCsv = () => {
    if (calendarEvents.length === 0) return;
    downloadCsv(
      'calendario_docente.csv',
      [
        ['Fecha', 'Tipo', 'Título', 'Detalle'],
        ...calendarEvents.map((event) => [event.date, event.type, event.title, event.detail]),
      ]
    );
    toast.success('Calendario exportado en CSV.');
  };

  const exportScheduleCsv = () => {
    if (scheduleEntries.length === 0) return;
    downloadCsv(
      'horario_docente.csv',
      [
        ['Día', 'Inicio', 'Fin', 'Código', 'Curso', 'Sección', 'Aula'],
        ...scheduleEntries.map((entry) => [
          entry.day,
          entry.startTime,
          entry.endTime,
          entry.courseCode,
          entry.courseName,
          entry.sectionCode,
          entry.classroom ?? '',
        ]),
      ]
    );
    toast.success('Horario exportado en CSV.');
  };

  const markNotification = async (notificationId: number) => {
    setMarkingNotificationId(notificationId);
    try {
      const response = await teacherNotificationService.markNotificationRead(notificationId);
      setNotifications((items) => items.map((item) => item.id === notificationId ? response.data : item));
    } catch {
      toast.error('No se pudo marcar la notificación.');
    } finally {
      setMarkingNotificationId(null);
    }
  };

  const markAllNotifications = async () => {
    try {
      await teacherNotificationService.markAllNotificationsRead();
      setNotifications((items) => items.map((item) => ({ ...item, read: true })));
    } catch {
      toast.error('No se pudieron marcar las notificaciones.');
    }
  };

  const clearFilters = () => {
    setQuery('');
    setPeriod('ALL');
    setStatus('ALL');
    setFocus('all');
  };

  const handlePaletteSelect = (item: CommandPaletteItem) => {
    setPaletteOpen(false);
    if (item.id.startsWith('view-')) {
      const next = item.id.replace('view-', '');
      if (isTeacherView(next)) {
        setView(next);
        navigate(`/my-sections?view=${next}`);
      }
      return;
    }
    if (item.id.startsWith('section-')) {
      navigate(`/my-sections/${item.id.replace('section-', '')}?tab=grades`);
    }
  };

  if (loading) {
    return <LoadingSpinner message="Consultando tus secciones..." />;
  }

  if (loadError && !data) {
    return (
      <div className="glass-panel teacher-panel">
        <LoadErrorPanel
          title="No se pudieron cargar tus secciones"
          message={loadError}
          onRetry={() => void loadSummary()}
          retrying={loading}
        />
      </div>
    );
  }

  if (!data) {
    return (
      <div className="glass-panel teacher-panel">
        <EmptyState
          icon={<LayoutGrid size={26} />}
          title="Ficha docente no vinculada"
          description="No se encontró una ficha de docente asociada a tu cuenta. Contacta a la administración para completar el vínculo."
        />
      </div>
    );
  }

  const hasFilters = Boolean(query.trim()) || period !== 'ALL' || status !== 'ALL' || focus !== 'all';
  const totalPending = totals.pendingSubmissions + totals.pendingJustifications + totals.pendingActs;

  return (
    <div className="page-stack teacher-portal">
      <PageHeader
        title={VIEW_TITLES[view]}
        subtitle={`${data.name} · ${data.faculty ?? 'Sin facultad asignada'}`}
        icon={view === 'schedule'
          ? <CalendarDays size={26} color="#ffffff" />
          : view === 'calendar'
            ? <CalendarRange size={26} color="#ffffff" />
            : view === 'reports'
              ? <BarChart3 size={26} color="#ffffff" />
              : <LayoutGrid size={26} color="#ffffff" />}
        breadcrumbs={[{ label: 'Mi espacio' }, { label: VIEW_TITLES[view] }]}
        badges={
          <>
            <Badge variant="outline" size="sm">{data.code}</Badge>
            {data.faculty && <Badge variant="outline" size="sm">{data.faculty}</Badge>}
          </>
        }
        actions={
          <Button
            size="sm"
            variant="secondary"
            leftIcon={<Search size={15} />}
            onClick={() => setPaletteOpen(true)}
            aria-keyshortcuts="Control+K Meta+K"
            title="Buscar sección o vista (Ctrl+K)"
          >
            Buscar <kbd className="command-trigger__kbd">Ctrl K</kbd>
          </Button>
        }
        stats={[
          { label: data.sections.length === 1 ? 'Sección' : 'Secciones', value: data.sections.length },
          { label: totals.students === 1 ? 'Estudiante' : 'Estudiantes', value: totals.students },
          {
            label: totals.pendingSubmissions === 1 ? 'Entrega pendiente' : 'Entregas pendientes',
            value: totals.pendingSubmissions,
          },
          {
            label: totals.pendingJustifications === 1 ? 'Justificación pendiente' : 'Justificaciones pendientes',
            value: totals.pendingJustifications,
          },
        ]}
      />

      {view === 'sections' && (
        <>
      {data.sections.length > 0 && (
        <section className="glass-panel teacher-action-center" aria-labelledby="teacher-actions-title">
          <SectionHeader
            compact
            icon={<ListChecks size={18} />}
            eyebrow="Prioridades"
            title="Centro de acciones"
            description="Lo que requiere tu atención en todas tus secciones."
            aside={
              <Badge variant={totalPending > 0 ? 'warning' : 'success'} size="sm" dot>
                {totalPending > 0 ? `${totalPending} pendientes` : 'Todo al día'}
              </Badge>
            }
          />

          <div className="teacher-action-center__grid">
            <div className="teacher-action-cards">
              <button
                type="button"
                className={`teacher-action-card is-grading${focus === 'grading' ? ' is-active' : ''}`}
                aria-pressed={focus === 'grading'}
                onClick={() => setFocus(focus === 'grading' ? 'all' : 'grading')}
              >
                <span className="teacher-action-card__icon"><ClipboardCheck size={18} /></span>
                <span className="teacher-action-card__value">{totals.pendingSubmissions}</span>
                <span className="teacher-action-card__label">Entregas por calificar</span>
                <span className="teacher-action-card__meta">
                  {totals.sectionsWithGrading === 1
                    ? '1 sección con pendientes'
                    : `${totals.sectionsWithGrading} secciones con pendientes`}
                </span>
                <ArrowRight size={15} className="teacher-action-card__arrow" aria-hidden="true" />
              </button>

              <button
                type="button"
                className={`teacher-action-card is-justifications${focus === 'justifications' ? ' is-active' : ''}`}
                aria-pressed={focus === 'justifications'}
                onClick={() => setFocus(focus === 'justifications' ? 'all' : 'justifications')}
              >
                <span className="teacher-action-card__icon"><MessageSquare size={18} /></span>
                <span className="teacher-action-card__value">{totals.pendingJustifications}</span>
                <span className="teacher-action-card__label">Justificaciones pendientes</span>
                <span className="teacher-action-card__meta">
                  {totals.sectionsWithJustifications === 1
                    ? '1 sección con solicitudes'
                    : `${totals.sectionsWithJustifications} secciones con solicitudes`}
                </span>
                <ArrowRight size={15} className="teacher-action-card__arrow" aria-hidden="true" />
              </button>

              <button
                type="button"
                className={`teacher-action-card is-acts${focus === 'acts' ? ' is-active' : ''}`}
                aria-pressed={focus === 'acts'}
                onClick={() => setFocus(focus === 'acts' ? 'all' : 'acts')}
              >
                <span className="teacher-action-card__icon"><CheckCircle2 size={18} /></span>
                <span className="teacher-action-card__value">{totals.pendingActs}</span>
                <span className="teacher-action-card__label">Actas por cerrar</span>
                <span className="teacher-action-card__meta">
                  {totals.pendingActs === 1 ? '1 sección con acta abierta' : `${totals.pendingActs} secciones con acta abierta`}
                </span>
                <ArrowRight size={15} className="teacher-action-card__arrow" aria-hidden="true" />
              </button>
            </div>

            <div className="teacher-agenda" aria-label="Clases de hoy">
              <div className="teacher-agenda__head">
                <div>
                  <span className="teacher-agenda__eyebrow">Hoy</span>
                  <strong><CalendarDays size={16} aria-hidden="true" /> Clases programadas</strong>
                </div>
                <Badge variant="outline" size="sm">{todaySections.length}</Badge>
              </div>

              {todaySections.length === 0 ? (
                <p className="teacher-agenda__empty">
                  <Clock3 size={15} aria-hidden="true" /> No tienes clases programadas para hoy.
                </p>
              ) : (
                <ul className="teacher-agenda__list">
                  {todaySections.map((section) => (
                    <li key={section.id}>
                      <span className="teacher-agenda__time">{section.schedule}</span>
                      <div>
                        <strong>{section.courseCode}-{section.sectionCode}</strong>
                        <span>{section.courseName}</span>
                      </div>
                    </li>
                  ))}
                </ul>
              )}

              {todaySections.length > 0 && (
                <Button
                  size="sm"
                  variant="ghost"
                  rightIcon={<ArrowRight size={14} />}
                  onClick={() => setFocus(focus === 'today' ? 'all' : 'today')}
                >
                  {focus === 'today' ? 'Ver todas las secciones' : 'Ver secciones de hoy'}
                </Button>
              )}
            </div>
          </div>

          {totals.withoutStudents > 0 && (
            <p className="teacher-action-warning">
              <AlertTriangle size={15} aria-hidden="true" />
              {totals.withoutStudents === 1
                ? '1 sección no tiene estudiantes matriculados.'
                : `${totals.withoutStudents} secciones no tienen estudiantes matriculados.`}
            </p>
          )}
        </section>
      )}

      {data.sections.length > 0 && (
        <section className="glass-panel teacher-panel teacher-notifications" aria-label="Novedades docentes">
          <SectionHeader
            compact
            icon={<Bell size={18} />}
            eyebrow="Bandeja"
            title="Novedades"
            description="Entregas, justificaciones y cambios recientes en tus secciones."
            aside={
              <Badge variant={unreadNotifications > 0 ? 'warning' : 'outline'} size="sm">
                {unreadNotifications > 0 ? `${unreadNotifications} sin leer` : 'Todo leído'}
              </Badge>
            }
          />
          <StudentNotificationsPanel
            notifications={notifications}
            loading={notificationsLoading}
            markingId={markingNotificationId}
            onMarkRead={markNotification}
            onMarkAll={markAllNotifications}
            pageSize={6}
          />
        </section>
      )}

      <section className="glass-panel teacher-panel" id="teacher-sections" aria-label="Secciones asignadas">
        <SectionHeader
          compact
          icon={<BookOpen size={18} />}
          eyebrow="Carga lectiva"
          title="Secciones asignadas"
          description="Consulta estudiantes, evaluaciones, horarios y el estado del acta."
          aside={
            <Badge variant="outline" size="sm">
              {filtered.length} de {data.sections.length}
            </Badge>
          }
        />

        {focus !== 'all' && (
          <div className="teacher-focus">
            <Badge variant="info" size="sm">Vista: {FOCUS_LABELS[focus]}</Badge>
            <Button size="sm" variant="ghost" onClick={() => setFocus('all')}>
              Quitar filtro
            </Button>
          </div>
        )}

        {data.sections.length > 0 && (
          <div className="teacher-toolbar">
            <div className="search-box">
              <Search size={15} color="var(--text-muted)" aria-hidden="true" />
              <input
                type="search"
                value={query}
                onChange={(event) => setQuery(event.target.value)}
                placeholder="Buscar por curso o código..."
                aria-label="Buscar sección por curso o código"
              />
            </div>
            <Select
              className="field-select"
              aria-label="Filtrar secciones por periodo"
              value={period}
              onChange={(event) => setPeriod(event.target.value)}
            >
              <option value="ALL">Todos los periodos</option>
              {periods.map((item) => (
                <option key={item} value={item}>{item}</option>
              ))}
            </Select>
            <Select
              className="field-select"
              aria-label="Filtrar secciones por estado del acta"
              value={status}
              onChange={(event) => setStatus(event.target.value)}
            >
              <option value="ALL">Todas las actas</option>
              <option value="ABIERTA">Acta abierta</option>
              <option value="CERRADA">Acta cerrada</option>
            </Select>
            {hasFilters && (
              <Button variant="ghost" size="sm" onClick={clearFilters}>
                Limpiar filtros
              </Button>
            )}
          </div>
        )}

        {filtered.length === 0 ? (
          <EmptyState
            compact
            icon={<BookOpen size={22} />}
            title={data.sections.length === 0 ? 'Sin secciones asignadas' : 'Sin coincidencias'}
            description={data.sections.length === 0
              ? 'Cuando la coordinación te asigne una sección, aparecerá aquí con sus acciones.'
              : 'Prueba con otro curso, periodo o estado del acta.'}
            action={data.sections.length > 0 ? (
              <Button variant="ghost" size="sm" onClick={clearFilters}>Limpiar filtros</Button>
            ) : undefined}
          />
        ) : (
          <div className="teacher-section-list">
            {filtered.map((section) => {
              const closed = section.actaStatus === 'CERRADA';
              const titleId = `teacher-section-${section.id}`;
              const pendingSubmissions = section.pendingSubmissions ?? 0;
              const pendingJustifications = section.pendingJustifications ?? 0;
              const hasPending = pendingSubmissions + pendingJustifications > 0;
              const targetTab = pendingSubmissions > 0
                ? 'coursework'
                : pendingJustifications > 0
                  ? 'attendance'
                  : closed
                    ? 'act'
                    : 'grades';
              const ctaLabel = pendingSubmissions > 0
                ? 'Calificar entregas'
                : pendingJustifications > 0
                  ? 'Revisar justificaciones'
                  : closed
                    ? 'Ver acta'
                    : 'Abrir sección';

              return (
                <article
                  key={section.id}
                  className={`teacher-section-row${hasPending ? ' is-pending' : ''}${closed ? ' is-closed' : ''}`}
                  aria-labelledby={titleId}
                  data-acta={closed ? 'closed' : 'open'}
                >
                  <div className="teacher-section-row__identity">
                    <span className="teacher-section-row__code">{section.courseCode}</span>
                    <div className="teacher-section-row__copy">
                      <h3 className="teacher-section-row__title" id={titleId}>
                        {section.courseName}
                      </h3>
                      <p className="teacher-section-row__meta">
                        Periodo {section.periodCode} · Sección {section.sectionCode}
                        {section.schedule && (
                          <>
                            <span className="teacher-section-row__sep">·</span>
                            <span className="teacher-section-row__schedule" title={section.schedule}>
                              <Clock3 size={12} aria-hidden="true" />
                              {section.schedule}
                            </span>
                          </>
                        )}
                      </p>
                    </div>
                  </div>

                  <div className="teacher-section-row__stats">
                    <span title={`${section.students} estudiantes`}>
                      <Users size={14} aria-hidden="true" />
                      <strong>{section.students}</strong>
                      <small>estudiantes</small>
                    </span>
                    <span title={`${section.evaluations} evaluaciones`}>
                      <ClipboardCheck size={14} aria-hidden="true" />
                      <strong>{section.evaluations}</strong>
                      <small>evaluaciones</small>
                    </span>
                  </div>

                  <div className="teacher-section-row__flags">
                    <Badge variant={closed ? 'success' : 'warning'} size="sm" dot>
                      {closed ? 'Acta cerrada' : 'Acta abierta'}
                    </Badge>
                    {pendingSubmissions > 0 && (
                      <Badge variant="warning" size="sm">
                        {pendingSubmissions} {pendingSubmissions === 1 ? 'entrega' : 'entregas'}
                      </Badge>
                    )}
                    {pendingJustifications > 0 && (
                      <Badge variant="info" size="sm">
                        {pendingJustifications} {pendingJustifications === 1 ? 'justificación' : 'justificaciones'}
                      </Badge>
                    )}
                    {!hasPending && (
                      <Badge variant="success" size="sm" dot>Sin pendientes</Badge>
                    )}
                  </div>

                  <div className="teacher-section-row__actions">
                    <Button
                      size="sm"
                      rightIcon={<ArrowRight size={14} />}
                      onClick={() => navigate(`/my-sections/${section.id}?tab=${targetTab}`)}
                      aria-label={`${ctaLabel} de ${section.courseCode}-${section.sectionCode}`}
                    >
                      {ctaLabel}
                    </Button>
                    <div
                      className="teacher-section-row__quick"
                      role="group"
                      aria-label={`Accesos rápidos de ${section.courseName}`}
                    >
                      {([
                        { tab: 'grades', label: 'Notas', icon: <Pencil size={15} /> },
                        { tab: 'gradebook', label: 'Libreta', icon: <Table2 size={15} /> },
                        { tab: 'attendance', label: 'Asistencia', icon: <UserCheck size={15} /> },
                        { tab: 'messages', label: 'Mensajes', icon: <MessageSquare size={15} /> },
                      ] as const).map((action) => (
                        <button
                          key={action.tab}
                          type="button"
                          className="teacher-quick-action"
                          title={`${action.label} · ${section.courseCode}-${section.sectionCode}`}
                          aria-label={`${action.label} de ${section.courseCode}-${section.sectionCode}`}
                          onClick={() => navigate(`/my-sections/${section.id}?tab=${action.tab}`)}
                        >
                          {action.icon}
                        </button>
                      ))}
                    </div>
                  </div>
                </article>
              );
            })}
          </div>
        )}
      </section>
        </>
      )}

      {view === 'schedule' && (
        <section className="glass-panel teacher-panel" aria-label="Horario semanal docente">
          <SectionHeader
            compact
            icon={<CalendarDays size={18} />}
            eyebrow="Semana"
            title="Horario semanal"
            description="Clases de todas tus secciones en una sola vista."
            aside={
              <>
                <Button
                  size="sm"
                  variant="ghost"
                  leftIcon={<Download size={14} />}
                  onClick={exportScheduleCsv}
                  disabled={scheduleEntries.length === 0}
                >
                  CSV
                </Button>
                <Badge variant="outline" size="sm">
                  {scheduleEntries.length} {scheduleEntries.length === 1 ? 'bloque' : 'bloques'}
                </Badge>
              </>
            }
          />
          {scheduleEntries.length === 0 ? (
            <EmptyState
              compact
              icon={<CalendarDays size={22} />}
              title="Sin horario registrado"
              description="Cuando tus secciones tengan horario asignado, aparecerá aquí."
            />
          ) : (
            <StudentSchedulePanel entries={scheduleEntries} />
          )}
        </section>
      )}

      {view === 'calendar' && (
        <section className="glass-panel teacher-panel" aria-label="Calendario docente">
          <SectionHeader
            compact
            icon={<CalendarRange size={18} />}
            eyebrow="Calendario"
            title="Agenda académica"
            description="Evaluaciones y entregas de todas tus secciones."
            aside={
              <>
                <Button
                  size="sm"
                  variant="ghost"
                  leftIcon={<Download size={14} />}
                  onClick={exportCalendarCsv}
                  disabled={calendarEvents.length === 0}
                >
                  CSV
                </Button>
                <Badge variant="outline" size="sm">
                  {calendarEvents.length} {calendarEvents.length === 1 ? 'evento' : 'eventos'}
                </Badge>
              </>
            }
          />
          {calendarLoading ? (
            <LoadingSpinner message="Cargando calendario docente..." />
          ) : (
            <StudentCalendarPanel events={calendarEvents} />
          )}
        </section>
      )}

      {view === 'reports' && (
        <section className="glass-panel teacher-panel" aria-label="Reportes de la carga lectiva">
          <SectionHeader
            compact
            icon={<BarChart3 size={18} />}
            eyebrow="Analítica"
            title="Reportes de la carga lectiva"
            description="Promedios, aprobación y asistencia por sección."
            aside={
              <>
                <Button
                  size="sm"
                  variant="ghost"
                  leftIcon={<Download size={14} />}
                  onClick={exportReportsCsv}
                  disabled={filteredReportRows.length === 0}
                >
                  CSV
                </Button>
                <Badge variant="outline" size="sm">
                  {filteredReportRows.length} {filteredReportRows.length === 1 ? 'sección' : 'secciones'}
                </Badge>
              </>
            }
          />

          <div className="teacher-report-toolbar">
            <div>
              <h3>Periodo de análisis</h3>
              <p>Compara la carga lectiva entre periodos disponibles.</p>
            </div>
            <Select
              className="field-select"
              aria-label="Filtrar reportes por periodo"
              value={reportPeriod}
              onChange={(event) => setReportPeriod(event.target.value)}
            >
              <option value="ALL">Todos los periodos</option>
              {teacherPeriods(sections ?? []).map((item) => (
                <option key={item} value={item}>{item}</option>
              ))}
            </Select>
          </div>

          {reportsLoading ? (
            <LoadingSpinner message="Calculando reportes..." />
          ) : filteredReportRows.length === 0 ? (
            <EmptyState
              compact
              icon={<BarChart3 size={22} />}
              title="Sin datos para reportar"
              description="Cuando tus secciones tengan estudiantes y evaluaciones, verás el análisis aquí."
            />
          ) : (
            <>
              <div className="section-summary-grid">
                <div className="section-summary-card">
                  <span>Secciones</span>
                  <strong>{filteredReportRows.length}</strong>
                  <small>Con carga activa</small>
                </div>
                <div className="section-summary-card">
                  <span>Estudiantes</span>
                  <strong>{reportSummary.students}</strong>
                  <small>En las secciones filtradas</small>
                </div>
                <div className="section-summary-card">
                  <span>Promedio general</span>
                  <strong className="is-success-text">{reportSummary.average ?? '—'}</strong>
                  <small>Escala 0 a 20</small>
                </div>
                <div className="section-summary-card">
                  <span>Aprobados</span>
                  <strong className="is-success-text">{reportSummary.approved}</strong>
                  <small>De {reportSummary.students} estudiantes</small>
                </div>
                <div className="section-summary-card">
                  <span>Asistencia</span>
                  <strong className={reportSummary.attendance != null && reportSummary.attendance < 75 ? 'is-warning-text' : 'is-success-text'}>
                    {reportSummary.attendance == null ? '—' : `${reportSummary.attendance}%`}
                  </strong>
                  <small>Promedio de secciones</small>
                </div>
              </div>

              {reportTrend.length > 0 && (
                <div className="teacher-trend">
                  <div className="teacher-trend__head">
                    <div>
                      <h3>Evolución por periodo</h3>
                      <p>Promedio y aprobación de los periodos registrados.</p>
                    </div>
                    <Badge variant="outline" size="sm">
                      {reportTrend.length} {reportTrend.length === 1 ? 'periodo' : 'periodos'}
                    </Badge>
                  </div>
                  <div className="teacher-trend__bars">
                    {reportTrend.map((point) => (
                      <div className="teacher-trend__item" key={point.period}>
                        <span className="teacher-trend__period">{point.period}</span>
                        <div className="teacher-trend__bar">
                          <span style={{ width: `${point.passRate ?? 0}%` }} />
                        </div>
                        <strong>{point.average ?? '—'}</strong>
                        <small>{point.attendance == null ? 'Sin asistencia' : `${point.attendance}% asistencia`}</small>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              <div className="teacher-report-grid">
                {filteredReportRows.map((row) => (
                  <article className="teacher-report-card" key={row.section.id}>
                    <header className="teacher-report-card__head">
                      <div>
                        <span className="teacher-report-card__code">{row.section.courseCode}</span>
                        <h3>{row.section.courseName}</h3>
                        <p>{row.section.periodCode} · Sección {row.section.sectionCode}</p>
                      </div>
                      <Badge variant={row.section.actaStatus === 'CERRADA' ? 'success' : 'warning'} size="sm" dot>
                        {row.section.actaStatus === 'CERRADA' ? 'Cerrada' : 'Abierta'}
                      </Badge>
                    </header>

                    <div className="teacher-report-card__stats">
                      <div>
                        <span>Promedio</span>
                        <strong>{row.average ?? '—'}</strong>
                      </div>
                      <div>
                        <span>Aprobados</span>
                        <strong>{row.approved}/{row.students}</strong>
                      </div>
                      <div>
                        <span>Asistencia</span>
                        <strong className={row.attendanceRate != null && row.attendanceRate < 75 ? 'is-warning-text' : 'is-success-text'}>
                          {row.attendanceRate == null ? '—' : `${row.attendanceRate}%`}
                        </strong>
                      </div>
                      <div>
                        <span>Pendientes</span>
                        <strong>{row.pending}</strong>
                      </div>
                    </div>

                    <div
                      className="teacher-report-card__bar"
                      role="progressbar"
                      aria-label={`Aprobación de ${row.section.courseName}`}
                      aria-valuemin={0}
                      aria-valuemax={100}
                      aria-valuenow={row.passRate ?? 0}
                    >
                      <span style={{ width: `${row.passRate ?? 0}%` }} />
                    </div>

                    <div className="teacher-report-card__footer">
                      <Badge variant={row.atRisk > 0 ? 'warning' : 'success'} size="sm">
                        {row.atRisk > 0 ? `${row.atRisk} en riesgo` : 'Sin riesgo académico'}
                      </Badge>
                      <Badge variant={row.passRate != null && row.passRate >= 70 ? 'success' : 'warning'} size="sm">
                        {row.passRate == null ? 'Sin notas' : `${row.passRate}% aprobación`}
                      </Badge>
                      <Button
                        size="sm"
                        variant="ghost"
                        rightIcon={<ArrowRight size={14} />}
                        onClick={() => navigate(`/my-sections/${row.section.id}`)}
                      >
                        Ver sección
                      </Button>
                    </div>
                  </article>
                ))}
              </div>
            </>
          )}
        </section>
      )}

      <TeacherCommandPalette
        open={paletteOpen}
        onClose={() => setPaletteOpen(false)}
        items={paletteItems}
        onSelect={handlePaletteSelect}
        placeholder="Buscar sección, vista o acción..."
        emptyTitle="Sin resultados"
        emptyDescription="Prueba con otro curso, periodo o nombre de vista."
      />
    </div>
  );
};
