import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  AlertTriangle,
  ArrowRight,
  BookOpen,
  CalendarClock,
  CalendarDays,
  CheckCircle2,
  ClipboardCheck,
  ClipboardList,
  Download,
  FileText,
  GraduationCap,
  History,
  Inbox,
  Layers,
  LayoutDashboard,
  Megaphone,
  MessageSquare,
  Search,
  TrendingUp,
} from 'lucide-react';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { EmptyState } from '../components/ui/EmptyState';
import { LoadingSpinner } from '../components/ui/LoadingSpinner';
import { LoadErrorPanel } from '../components/ui/LoadErrorPanel';
import { Modal } from '../components/ui/Modal';
import { PageHeader } from '../components/ui/PageHeader';
import { SectionHeader } from '../components/ui/SectionHeader';
import { Select } from '../components/ui/Select';
import { CourseDetailPanel } from '../components/portal/CourseDetailPanel';
import { StudentAnnouncementsPanel } from '../components/portal/StudentAnnouncementsPanel';
import { StudentAttendancePanel } from '../components/portal/StudentAttendancePanel';
import { StudentCalendarPanel } from '../components/portal/StudentCalendarPanel';
import { StudentCourseworkPanel } from '../components/portal/StudentCourseworkPanel';
import { StudentNotificationsPanel } from '../components/portal/StudentNotificationsPanel';
import { MessagesPanel } from '../components/portal/MessagesPanel';
import { StudentServicesPanel } from '../components/portal/StudentServicesPanel';
import { StudentEvaluationsPanel } from '../components/portal/StudentEvaluationsPanel';
import { StudentPlanPanel } from '../components/portal/StudentPlanPanel';
import { StudentSchedulePanel } from '../components/portal/StudentSchedulePanel';
import type { StudentScheduleEntry } from '../components/portal/StudentSchedulePanel';
import { useToast } from '../contexts/ToastContext';
import { useConfirm } from '../contexts/ConfirmContext';
import { portalService } from '../services/portalService';
import { reportService } from '../services/reportService';
import { requestService } from '../services/requestService';
import { approvalService } from '../services/approvalService';
import type { TeacherRequestDto } from '../services/approvalService';
import { studentNotificationService } from '../services/studentNotificationService';
import { messagingService } from '../services/messagingService';
import type { ConversationMessageDto, DirectMessageDto } from '../services/messagingService';
import { fileService } from '../services/fileService';
import { rubricService } from '../services/rubricService';
import type { RubricNoteDto } from '../services/rubricService';
import { academicInputStyle } from '../components/academic/AcademicUi';
import { getApiErrorMessage, getApiErrorStatus } from '../utils/apiErrors';
import { todayLocalIso } from '../utils/date';
import { STUDENT_VIEW_TITLES } from '../utils/pageTitles';
import type { PortalAnnouncementDto, PortalAttendanceDto, PortalCourseworkDto, PortalCourseDto, PortalGradeDto, PortalTaskDto, StudentAccountDto, StudentPortalDto, TeacherEvaluationDto, TeacherEvaluationPayload } from '../services/portalService';
import type { RequestPayload, StudentRequestDto } from '../services/requestService';
import type { StudentNotificationDto } from '../services/studentNotificationService';
import {
  attendanceRate,
  averageByPeriod,
  buildStudentAlerts,
  conditionLabel,
  courseAverage,
  courseAverageStatus,
  filterHistory,
  globalAttendance,
  periodAverage,
} from '../utils/portal';
import { buildStudentCalendar } from '../utils/studentCalendar';

const formatDate = (value?: string | null): string => {
  if (!value) return '—';
  const date = new Date(`${value}T00:00:00`);
  return Number.isNaN(date.getTime())
    ? value
    : date.toLocaleDateString('es-PE', { day: '2-digit', month: 'short', year: 'numeric' });
};

type StudentView =
  | 'resumen'
  | 'cursos'
  | 'trabajo'
  | 'bandeja'
  | 'servicios'
  | 'horario'
  | 'evaluaciones'
  | 'calendario'
  | 'malla'
  | 'historial';

const VIEW_KEYS: StudentView[] = [
  'resumen', 'cursos', 'trabajo', 'bandeja', 'servicios',
  'horario', 'evaluaciones', 'calendario', 'malla', 'historial',
];

const isStudentView = (value: string | null): value is StudentView =>
  value !== null && VIEW_KEYS.includes(value as StudentView);

const INBOX_TAB_KEYS = ['comunicados', 'notificaciones', 'mensajes'] as const;

type InboxTab = (typeof INBOX_TAB_KEYS)[number];

const INBOX_TAB_IDS: Record<InboxTab, string> = {
  comunicados: 'student-inbox-tab-comunicados',
  notificaciones: 'student-inbox-tab-notificaciones',
  mensajes: 'student-inbox-tab-mensajes',
};

const INBOX_PANEL_IDS: Record<InboxTab, string> = {
  comunicados: 'student-inbox-panel-comunicados',
  notificaciones: 'student-inbox-panel-notificaciones',
  mensajes: 'student-inbox-panel-mensajes',
};

const CALENDAR_TYPE_LABELS: Record<string, string> = {
  EVALUACION: 'Evaluación',
  TAREA: 'Tarea',
  PERIODO: 'Periodo',
  MATRICULA: 'Matrícula',
};

export const StudentPortalPage: React.FC = () => {
  const toast = useToast();
  const { confirm } = useConfirm();
  const [searchParams, setSearchParams] = useSearchParams();
  const [view, setView] = useState<StudentView>(() => {
    const query = searchParams.get('view');
    return isStudentView(query) ? query : 'resumen';
  });
  const [inboxTab, setInboxTab] = useState<InboxTab>(() => {
    const tab = searchParams.get('tab');
    return tab === 'notificaciones' || tab === 'mensajes' ? tab : 'comunicados';
  });
  const [data, setData] = useState<StudentPortalDto | null>(null);
  const [history, setHistory] = useState<PortalCourseDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [historyLoading, setHistoryLoading] = useState(true);
  const [selected, setSelected] = useState<PortalCourseDto | null>(null);
  const [historyPeriod, setHistoryPeriod] = useState('ALL');
  const [historyQuery, setHistoryQuery] = useState('');
  const [downloadingPdf, setDownloadingPdf] = useState(false);
  const [downloadingReport, setDownloadingReport] = useState(false);
  const [attendanceCourse, setAttendanceCourse] = useState<PortalCourseDto | null>(null);
  const [rubricOpen, setRubricOpen] = useState(false);
  const [rubricEvaluationName, setRubricEvaluationName] = useState('');
  const [rubric, setRubric] = useState<RubricNoteDto | null>(null);
  const [rubricLoading, setRubricLoading] = useState(false);
  const [rubricError, setRubricError] = useState<string | null>(null);
  const [attendanceRecords, setAttendanceRecords] = useState<PortalAttendanceDto[]>([]);
  const [attendanceLoading, setAttendanceLoading] = useState(false);
  const [justifyRecord, setJustifyRecord] = useState<PortalAttendanceDto | null>(null);
  const [justifyReason, setJustifyReason] = useState('');
  const [justifyFile, setJustifyFile] = useState<File | null>(null);
  const [justifyError, setJustifyError] = useState<string | null>(null);
  const [justifySaving, setJustifySaving] = useState(false);
  const [announcements, setAnnouncements] = useState<PortalAnnouncementDto[]>([]);
  const [announcementsLoading, setAnnouncementsLoading] = useState(true);
  const [markingAnnouncementId, setMarkingAnnouncementId] = useState<number | null>(null);
  const [coursework, setCoursework] = useState<PortalCourseworkDto>({ materials: [], tasks: [] });
  const [courseworkLoading, setCourseworkLoading] = useState(true);
  const [taskToSubmit, setTaskToSubmit] = useState<PortalTaskDto | null>(null);
  const [submissionContent, setSubmissionContent] = useState('');
  const [submissionLink, setSubmissionLink] = useState('');
  const [submissionFile, setSubmissionFile] = useState<File | null>(null);
  const [submissionError, setSubmissionError] = useState<string | null>(null);
  const [submissionSaving, setSubmissionSaving] = useState(false);
  const [requests, setRequests] = useState<StudentRequestDto[]>([]);
  const [requestsLoading, setRequestsLoading] = useState(true);
  const [reviewRequests, setReviewRequests] = useState<TeacherRequestDto[]>([]);
  const [reviewTarget, setReviewTarget] = useState<PortalGradeDto | null>(null);
  const [reviewReason, setReviewReason] = useState('');
  const [reviewError, setReviewError] = useState<string | null>(null);
  const [reviewSaving, setReviewSaving] = useState(false);
  const [downloadingEnrollment, setDownloadingEnrollment] = useState(false);
  const [cancelingRequestId, setCancelingRequestId] = useState<number | null>(null);
  const [notifications, setNotifications] = useState<StudentNotificationDto[]>([]);
  const [notificationsLoading, setNotificationsLoading] = useState(true);
  const [markingNotificationId, setMarkingNotificationId] = useState<number | null>(null);
  const [conversations, setConversations] = useState<ConversationMessageDto[]>([]);
  const [messages, setMessages] = useState<DirectMessageDto[]>([]);
  const [selectedConversationKey, setSelectedConversationKey] = useState<string | null>(null);
  const selectedConversationKeyRef = useRef<string | null>(null);
  selectedConversationKeyRef.current = selectedConversationKey;
  const [conversationsLoading, setConversationsLoading] = useState(false);
  const [messagesLoading, setMessagesLoading] = useState(false);
  const [messageSending, setMessageSending] = useState(false);
  const [messageAttachmentSending, setMessageAttachmentSending] = useState(false);
  const [teacherEvaluations, setTeacherEvaluations] = useState<TeacherEvaluationDto[]>([]);
  const [teacherEvaluationsLoading, setTeacherEvaluationsLoading] = useState(true);
  const [savingEvaluationSectionId, setSavingEvaluationSectionId] = useState<number | null>(null);
  const [account, setAccount] = useState<StudentAccountDto | null>(null);
  const [accountLoading, setAccountLoading] = useState(true);

  useEffect(() => {
    const query = searchParams.get('view');
    setView(isStudentView(query) ? query : 'resumen');
    const tab = searchParams.get('tab');
    if (tab === 'notificaciones' || tab === 'comunicados' || tab === 'mensajes') {
      setInboxTab(tab);
    }
  }, [searchParams]);

  const changeView = (next: StudentView) => {
    setView(next);
    const params = new URLSearchParams(searchParams);
    params.set('view', next);
    if (next !== 'bandeja') {
      params.delete('tab');
    }
    setSearchParams(params, { replace: true });
  };

  const openReviewRequest = (grade: PortalGradeDto) => {
    if (grade.evaluationId == null) return;
    setReviewTarget(grade);
    setReviewReason('');
    setReviewError(null);
  };

  const submitReviewRequest = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!reviewTarget?.evaluationId) return;
    if (reviewReason.trim().length < 10) {
      setReviewError('Describe el motivo con al menos 10 caracteres.');
      return;
    }
    setReviewSaving(true);
    try {
      const response = await approvalService.createReviewRequest(reviewTarget.evaluationId, {
        reason: reviewReason.trim(),
      });
      setReviewRequests((items) => [response.data, ...items]);
      setReviewTarget(null);
      toast.success('Solicitud de revisión enviada al docente.');
    } catch (err) {
      setReviewError(getApiErrorMessage(err, 'No se pudo enviar la solicitud de revisión.'));
    } finally {
      setReviewSaving(false);
    }
  };

  const changeInboxTab = (next: InboxTab) => {
    setInboxTab(next);
    const params = new URLSearchParams(searchParams);
    params.set('view', 'bandeja');
    params.set('tab', next);
    setSearchParams(params, { replace: true });
  };

  const handleInboxTabKeyDown = (event: React.KeyboardEvent<HTMLButtonElement>, current: InboxTab) => {
    if (!['ArrowRight', 'ArrowLeft', 'Home', 'End'].includes(event.key)) return;
    event.preventDefault();
    const index = INBOX_TAB_KEYS.indexOf(current);
    let nextIndex = index;
    if (event.key === 'ArrowRight') nextIndex = (index + 1) % INBOX_TAB_KEYS.length;
    else if (event.key === 'ArrowLeft') nextIndex = (index - 1 + INBOX_TAB_KEYS.length) % INBOX_TAB_KEYS.length;
    else if (event.key === 'Home') nextIndex = 0;
    else if (event.key === 'End') nextIndex = INBOX_TAB_KEYS.length - 1;
    const next = INBOX_TAB_KEYS[nextIndex];
    changeInboxTab(next);
    window.requestAnimationFrame(() => document.getElementById(INBOX_TAB_IDS[next])?.focus());
  };

  const loadSummary = useCallback(async () => {
    setLoading(true);
    setLoadError(null);
    try {
      const response = await portalService.getStudentSummary();
      setData(response.data);
    } catch (err) {
      if (getApiErrorStatus(err) === 404) {
        setData(null);
      } else {
        setLoadError(getApiErrorMessage(err, 'No se pudo cargar tu avance académico.'));
      }
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadSummary();

    portalService
      .getStudentHistory()
      .then((res) => setHistory(res.data))
      .catch(() => toast.error('No se pudo cargar tu historial académico'))
      .finally(() => setHistoryLoading(false));

    portalService
      .getStudentAnnouncements()
      .then((res) => setAnnouncements(res.data))
      .catch(() => toast.error('No se pudieron cargar los comunicados'))
      .finally(() => setAnnouncementsLoading(false));

    portalService
      .getStudentCoursework()
      .then((res) => setCoursework(res.data))
      .catch(() => toast.error('No se pudieron cargar los materiales y tareas'))
      .finally(() => setCourseworkLoading(false));

    requestService
      .getStudentRequests()
      .then((res) => setRequests(res.data))
      .catch(() => toast.error('No se pudieron cargar tus solicitudes'))
      .finally(() => setRequestsLoading(false));

    approvalService
      .getStudentReviewRequests()
      .then((res) => setReviewRequests(res.data))
      .catch(() => undefined);

    studentNotificationService
      .getStudentNotifications()
      .then((res) => setNotifications(res.data))
      .catch(() => toast.error('No se pudieron cargar tus notificaciones'))
      .finally(() => setNotificationsLoading(false));

    portalService
      .getStudentTeacherEvaluations()
      .then((res) => setTeacherEvaluations(res.data))
      .catch(() => toast.error('No se pudieron cargar tus evaluaciones docentes'))
      .finally(() => setTeacherEvaluationsLoading(false));

    portalService
      .getStudentPayments()
      .then((res) => setAccount(res.data))
      .catch(() => toast.error('No se pudo cargar tu estado de cuenta'))
      .finally(() => setAccountLoading(false));
  }, [loadSummary, toast]);

  const currentAttendance = useMemo(() => globalAttendance(data?.courses ?? []), [data]);
  const alerts = useMemo(
    () => buildStudentAlerts(data?.courses ?? [], data?.minimumGrade ?? 12),
    [data]
  );
  const unreadAnnouncements = useMemo(
    () => announcements.filter((announcement) => !announcement.read).length,
    [announcements]
  );
  const pendingTasks = useMemo(
    () => coursework.tasks.filter((task) => !task.submission).length,
    [coursework]
  );
  const pendingRequests = useMemo(
    () => requests.filter((request) => request.status === 'PENDIENTE').length,
    [requests]
  );

  const historyPeriods = useMemo(
    () => Array.from(new Set(history.map((course) => course.periodCode))).sort((a, b) => b.localeCompare(a)),
    [history]
  );
  const historyCredits = useMemo(
    () => history.reduce((sum, course) => sum + (course.credits ?? 0), 0),
    [history]
  );

  const filteredHistory = useMemo(
    () => filterHistory(history, historyPeriod, historyQuery),
    [history, historyPeriod, historyQuery]
  );

  const historyByPeriod = useMemo(() => {
    const groups = new Map<string, PortalCourseDto[]>();
    filteredHistory.forEach((course) => {
      groups.set(course.periodCode, [...(groups.get(course.periodCode) ?? []), course]);
    });
    return Array.from(groups.entries());
  }, [filteredHistory]);

  const evolution = useMemo(() => averageByPeriod(history), [history]);
  const calendarEvents = useMemo(
    () => buildStudentCalendar(data, coursework.tasks),
    [data, coursework.tasks]
  );
  const unreadNotifications = useMemo(
    () => notifications.filter((notification) => !notification.read).length,
    [notifications]
  );
  const unreadMessages = useMemo(
    () => conversations.reduce((sum, conversation) => sum + conversation.unreadCount, 0),
    [conversations]
  );
  const upcomingTasks = useMemo(
    () => coursework.tasks
      .filter((task) => !task.submission)
      .sort((a, b) => a.dueDate.localeCompare(b.dueDate))
      .slice(0, 4),
    [coursework.tasks]
  );
  const todayISO = useMemo(() => todayLocalIso(), []);
  const upcomingEvents = useMemo(
    () => calendarEvents.filter((event) => event.date >= todayISO).slice(0, 5),
    [calendarEvents, todayISO]
  );

  const scheduleEntries = useMemo<StudentScheduleEntry[]>(() => {
    const entries: StudentScheduleEntry[] = [];
    (data?.courses ?? []).forEach((course) => {
      (course.scheduleBlocks ?? []).forEach((block) => {
        entries.push({
          ...block,
          courseCode: course.courseCode,
          courseName: course.courseName,
        });
      });
    });
    return entries;
  }, [data]);

  const downloadConstancia = async (course: PortalCourseDto) => {
    setDownloadingPdf(true);
    try {
      const filename = await reportService.exportStudentConstancia(course.sectionId);
      toast.success(`Constancia generada: ${filename}`);
    } catch {
      toast.error('No se pudo generar la constancia de notas.');
    } finally {
      setDownloadingPdf(false);
    }
  };

  const downloadReport = async () => {
    setDownloadingReport(true);
    try {
      const filename = await reportService.exportStudentReport();
      toast.success(`Reporte generado: ${filename}`);
    } catch {
      toast.error('No se pudo generar el reporte de avance.');
    } finally {
      setDownloadingReport(false);
    }
  };

  const openAttendance = async (course: PortalCourseDto) => {
    setAttendanceCourse(course);
    setAttendanceRecords([]);
    setAttendanceLoading(true);
    try {
      const response = await portalService.getStudentAttendance(course.sectionId);
      setAttendanceRecords(response.data);
    } catch {
      toast.error('No se pudo cargar la asistencia del curso.');
    } finally {
      setAttendanceLoading(false);
    }
  };

  const openRubric = async (evaluationId: number, evaluationName?: string) => {
    setSelected(null);
    setRubricEvaluationName(evaluationName ?? 'Evaluación');
    setRubric(null);
    setRubricError(null);
    setRubricOpen(true);
    setRubricLoading(true);
    try {
      const response = await rubricService.getMyRubric(evaluationId);
      setRubric(response.data);
    } catch (err) {
      setRubricError(getApiErrorMessage(err, 'No se pudo cargar la rúbrica de la evaluación.'));
    } finally {
      setRubricLoading(false);
    }
  };

  const openJustification = (record: PortalAttendanceDto) => {
    setJustifyRecord(record);
    setJustifyReason('');
    setJustifyFile(null);
    setJustifyError(null);
  };

  const submitJustification = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!justifyRecord?.id) return;
    const reason = justifyReason.trim();
    if (reason.length < 10) {
      setJustifyError('Describe el motivo con al menos 10 caracteres.');
      return;
    }

    setJustifySaving(true);
    try {
      await portalService.requestAttendanceJustification(justifyRecord.id, reason, justifyFile);
      toast.success('Justificación enviada. El docente la revisará.');
      setJustifyRecord(null);
      if (attendanceCourse) {
        const response = await portalService.getStudentAttendance(attendanceCourse.sectionId);
        setAttendanceRecords(response.data);
      }
    } catch (err) {
      setJustifyError(getApiErrorMessage(err, 'No se pudo enviar la justificación.'));
    } finally {
      setJustifySaving(false);
    }
  };

  const [markingAllAnnouncements, setMarkingAllAnnouncements] = useState(false);

  const markAnnouncementRead = async (announcementId: number) => {
    setMarkingAnnouncementId(announcementId);
    try {
      const response = await portalService.markStudentAnnouncementRead(announcementId);
      setAnnouncements((items) => items.map((item) =>
        item.id === announcementId ? { ...item, ...response.data } : item
      ));
    } catch {
      toast.error('No se pudo marcar el comunicado como leído.');
    } finally {
      setMarkingAnnouncementId(null);
    }
  };

  const markAllAnnouncementsRead = async () => {
    const unreadIds = announcements.filter((item) => !item.read).map((item) => item.id);
    if (unreadIds.length === 0) return;
    setMarkingAllAnnouncements(true);
    try {
      const results = await Promise.allSettled(
        unreadIds.map((id) => portalService.markStudentAnnouncementRead(id))
      );
      const updatedById = new Map<number, typeof announcements[number]>();
      results.forEach((result, index) => {
        if (result.status === 'fulfilled') {
          updatedById.set(unreadIds[index], result.value.data);
        }
      });
      if (updatedById.size > 0) {
        setAnnouncements((items) =>
          items.map((item) => {
            const updated = updatedById.get(item.id);
            return updated ? { ...item, ...updated } : item;
          })
        );
      }
      if (updatedById.size === unreadIds.length) {
        toast.success('Todos los comunicados se marcaron como leídos.');
      } else {
        toast.warning('Algunos comunicados no se pudieron marcar como leídos.');
      }
    } finally {
      setMarkingAllAnnouncements(false);
    }
  };

  const openTaskSubmission = (task: PortalTaskDto) => {
    setTaskToSubmit(task);
    setSubmissionContent(task.submission?.content ?? '');
    setSubmissionLink(task.submission?.link ?? '');
    setSubmissionFile(null);
    setSubmissionError(null);
  };

  const submitTaskSubmission = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!taskToSubmit) return;

    const content = submissionContent.trim();
    const link = submissionLink.trim();
    if (!content && !link && !submissionFile) {
      setSubmissionError('Registra el contenido, un enlace o un archivo adjunto.');
      return;
    }

    setSubmissionSaving(true);
    try {
      const response = await portalService.submitStudentTask(taskToSubmit.id, {
        content: content || undefined,
        link: link || undefined,
      }, submissionFile);
      setCoursework((current) => ({
        ...current,
        tasks: current.tasks.map((task) =>
          task.id === response.data.taskId ? { ...task, submission: response.data } : task
        ),
      }));
      setTaskToSubmit(null);
      toast.success('Entrega registrada correctamente.');
    } catch (err) {
      setSubmissionError(getApiErrorMessage(err, 'No se pudo registrar la entrega.'));
    } finally {
      setSubmissionSaving(false);
    }
  };

  const downloadEnrollmentCertificate = async () => {
    setDownloadingEnrollment(true);
    try {
      const filename = await reportService.exportStudentEnrollment();
      toast.success(`Constancia generada: ${filename}`);
    } catch {
      toast.error('No se pudo generar la constancia de matrícula.');
    } finally {
      setDownloadingEnrollment(false);
    }
  };

  const createStudentRequest = async (payload: RequestPayload): Promise<string | null> => {
    try {
      const response = await requestService.createStudentRequest(payload);
      setRequests((current) => [response.data, ...current]);
      toast.success('Solicitud registrada. La administración la revisará.');
      return null;
    } catch (err) {
      return getApiErrorMessage(err, 'No se pudo registrar la solicitud.');
    }
  };

  const cancelStudentRequest = async (request: StudentRequestDto) => {
    const ok = await confirm({
      title: 'Cancelar solicitud',
      message: `La solicitud de ${request.type === 'RETIRO_CURSO' ? 'retiro de curso' : request.type === 'CAMBIO_SECCION' ? 'cambio de sección' : 'gestión académica'} quedará cancelada.`,
      confirmLabel: 'Cancelar solicitud',
      cancelLabel: 'Volver',
      variant: 'danger',
    });
    if (!ok) return;

    setCancelingRequestId(request.id);
    try {
      const response = await requestService.cancelStudentRequest(request.id);
      setRequests((current) => current.map((item) =>
        item.id === request.id ? response.data : item
      ));
      toast.success('Solicitud cancelada.');
    } catch (err) {
      toast.error(getApiErrorMessage(err, 'No se pudo cancelar la solicitud.'));
    } finally {
      setCancelingRequestId(null);
    }
  };

  const markNotification = async (notificationId: number) => {
    setMarkingNotificationId(notificationId);
    try {
      const response = await studentNotificationService.markNotificationRead(notificationId);
      setNotifications((current) => current.map((item) =>
        item.id === notificationId ? response.data : item
      ));
    } catch {
      toast.error('No se pudo marcar la notificación como leída.');
    } finally {
      setMarkingNotificationId(null);
    }
  };

  const markAllNotifications = async () => {
    try {
      await studentNotificationService.markAllNotificationsRead();
      setNotifications((current) => current.map((item) => ({ ...item, read: true })));
      toast.success('Notificaciones marcadas como leídas.');
    } catch {
      toast.error('No se pudieron marcar las notificaciones.');
    }
  };

  const conversationKey = (conversation: ConversationMessageDto): string =>
    `${conversation.sectionId}-${conversation.teacherId}-${conversation.studentId}`;

  const loadStudentConversation = async (conversation: ConversationMessageDto) => {
    setMessagesLoading(true);
    try {
      const response = await messagingService.getStudentConversation(
        conversation.sectionId,
        conversation.teacherId
      );
      setMessages(response.data);
      setConversations((items) => items.map((item) => (
        conversationKey(item) === conversationKey(conversation)
          ? { ...item, unreadCount: 0 }
          : item
      )));
    } catch {
      toast.error('No se pudo cargar la conversación.');
    } finally {
      setMessagesLoading(false);
    }
  };

  useEffect(() => {
    // Se cargan al iniciar para que la pestaña Mensajes y el contador de la
    // bandeja muestren datos reales aunque el usuario aún no entre a la pestaña.
    setConversationsLoading(true);
    messagingService.getStudentConversations()
      .then((response) => setConversations(response.data))
      .catch(() => toast.error('No se pudieron cargar los mensajes.'))
      .finally(() => setConversationsLoading(false));
  }, [toast]);

  useEffect(() => {
    if (inboxTab !== 'mensajes') return;
    const timer = window.setInterval(() => {
      messagingService.getStudentConversations()
        .then((response) => setConversations(response.data))
        .catch(() => undefined);
    }, 15_000);
    return () => window.clearInterval(timer);
  }, [inboxTab]);

  useEffect(() => {
    if (inboxTab !== 'mensajes') return;
    const controller = new AbortController();
    let retryTimer: number | undefined;
    let stopped = false;

    const connect = async () => {
      try {
        await messagingService.streamMessages((message) => {
          const key = `${message.sectionId}-${message.teacherId}-${message.studentId}`;
          if (key === selectedConversationKeyRef.current) {
            setMessages((items) => (
              items.some((item) => item.id === message.id) ? items : [...items, message]
            ));
          } else {
            toast.success(`Nuevo mensaje de ${message.teacherName || 'un docente'}.`);
          }
          messagingService.getStudentConversations()
            .then((response) => setConversations(response.data))
            .catch(() => undefined);
        }, (receipt) => {
          const key = `${receipt.sectionId}-${receipt.teacherId}-${receipt.studentId}`;
          if (key !== selectedConversationKeyRef.current) return;
          setMessages((items) => items.map((item) => (
            item.senderRole === 'ESTUDIANTE'
              ? { ...item, read: true, readAt: receipt.readAt }
              : item
          )));
        }, controller.signal);
      } catch {
        if (stopped || controller.signal.aborted) return;
        retryTimer = window.setTimeout(() => void connect(), 3_000);
      }
    };

    void connect();
    return () => {
      stopped = true;
      controller.abort();
      if (retryTimer) window.clearTimeout(retryTimer);
    };
  }, [inboxTab, toast]);

  useEffect(() => {
    if (inboxTab !== 'mensajes' || !selectedConversationKey) return;
    const conversation = conversations.find((item) => conversationKey(item) === selectedConversationKey);
    if (!conversation) return;
    const timer = window.setInterval(() => {
      messagingService.getStudentConversation(conversation.sectionId, conversation.teacherId)
        .then((response) => setMessages(response.data))
        .catch(() => undefined);
    }, 4_000);
    return () => window.clearInterval(timer);
  }, [inboxTab, selectedConversationKey, conversations]);

  useEffect(() => {
    if (inboxTab !== 'mensajes' || selectedConversationKey || conversations.length === 0) return;
    const first = conversations[0];
    setSelectedConversationKey(conversationKey(first));
    void loadStudentConversation(first);
  }, [inboxTab, conversations, selectedConversationKey]);

  const selectStudentConversation = (conversation: ConversationMessageDto) => {
    setSelectedConversationKey(conversationKey(conversation));
    void loadStudentConversation(conversation);
  };

  const sendStudentMessage = async (content: string): Promise<boolean> => {
    if (!selectedConversationKey) return false;
    const conversation = conversations.find((item) => conversationKey(item) === selectedConversationKey);
    if (!conversation) return false;
    setMessageSending(true);
    try {
      const response = await messagingService.sendStudentMessage(
        conversation.sectionId,
        conversation.teacherId,
        content
      );
      setMessages((items) => [...items, response.data]);
      setConversations((items) => items.map((item) => (
        conversationKey(item) === selectedConversationKey
          ? { ...item, lastMessage: content, lastMessageAt: response.data.createdAt }
          : item
      )));
      return true;
    } catch {
      toast.error('No se pudo enviar el mensaje.');
      return false;
    } finally {
      setMessageSending(false);
    }
  };

  const sendStudentAttachment = async (file: File, content: string): Promise<boolean> => {
    if (!selectedConversationKey) return false;
    const conversation = conversations.find((item) => conversationKey(item) === selectedConversationKey);
    if (!conversation) return false;
    setMessageAttachmentSending(true);
    try {
      const response = await messagingService.sendStudentAttachment(
        conversation.sectionId,
        conversation.teacherId,
        content,
        file
      );
      setMessages((items) => [...items, response.data]);
      setConversations((items) => items.map((item) => (
        conversationKey(item) === selectedConversationKey
          ? {
            ...item,
            lastMessage: content || `Adjunto: ${response.data.attachmentName ?? file.name}`,
            lastMessageAt: response.data.createdAt,
          }
          : item
      )));
      return true;
    } catch (err) {
      toast.error(getApiErrorMessage(err, 'No se pudo enviar el adjunto.'));
      return false;
    } finally {
      setMessageAttachmentSending(false);
    }
  };

  const downloadMessageAttachment = async (message: DirectMessageDto) => {
    try {
      await fileService.downloadAttachment('messages', message.id, message.attachmentName ?? 'adjunto');
    } catch {
      toast.error('No se pudo descargar el adjunto.');
    }
  };

  const downloadMaterialAttachment = async (material: { id: number; attachmentName?: string | null }) => {
    try {
      await fileService.downloadAttachment('materials', material.id, material.attachmentName ?? 'material');
    } catch {
      toast.error('No se pudo descargar el archivo del material.');
    }
  };

  const downloadSubmissionAttachment = async (submission: { id: number; attachmentName?: string | null }) => {
    try {
      await fileService.downloadAttachment('submissions', submission.id, submission.attachmentName ?? 'entrega');
    } catch {
      toast.error('No se pudo descargar el archivo de la entrega.');
    }
  };

  const downloadJustificationAttachment = async (record: PortalAttendanceDto) => {
    if (!record.justificationId) return;
    try {
      await fileService.downloadAttachment(
        'justifications',
        record.justificationId,
        record.justificationAttachmentName ?? 'sustento'
      );
    } catch {
      toast.error('No se pudo descargar el sustento de la justificación.');
    }
  };

  const saveTeacherEvaluation = async (
    sectionId: number,
    payload: TeacherEvaluationPayload
  ): Promise<string | null> => {
    setSavingEvaluationSectionId(sectionId);
    try {
      const response = await portalService.saveStudentTeacherEvaluation(sectionId, payload);
      setTeacherEvaluations((current) => {
        const exists = current.some((item) => item.sectionId === sectionId);
        return exists
          ? current.map((item) => item.sectionId === sectionId ? response.data : item)
          : [response.data, ...current];
      });
      toast.success('Evaluación docente registrada.');
      return null;
    } catch (err) {
      return getApiErrorMessage(err, 'No se pudo registrar la evaluación docente.');
    } finally {
      setSavingEvaluationSectionId(null);
    }
  };

  if (loading) {
    return <LoadingSpinner message="Consultando tu avance académico..." />;
  }

  if (loadError && !data) {
    return (
      <div className="glass-panel student-panel">
        <LoadErrorPanel
          title="No se pudo cargar tu avance académico"
          message={loadError}
          onRetry={() => void loadSummary()}
          retrying={loading}
        />
      </div>
    );
  }

  if (!data) {
    return (
      <div className="glass-panel student-panel">
        <EmptyState
          icon={<GraduationCap size={26} />}
          title="Ficha estudiantil no vinculada"
          description="No se encontró una ficha de estudiante asociada a tu cuenta. Contacta a la administración para completar el vínculo."
        />
      </div>
    );
  }

  const evaluationCount = data.courses.reduce((sum, course) => sum + course.grades.length, 0);
  const viewTitle = STUDENT_VIEW_TITLES[view];

  return (
    <div className="page-stack student-portal-page">
      <PageHeader
        title={viewTitle}
        subtitle={`${data.firstName} ${data.lastName} · ${data.career ?? 'Sin carrera asignada'}`}
        icon={<GraduationCap size={26} color="#ffffff" />}
        breadcrumbs={[{ label: 'Mi avance académico' }, { label: viewTitle }]}
        badges={
          <>
            <Badge variant="outline" size="sm">{data.code}</Badge>
            <Badge variant="outline" size="sm">Ciclo {data.currentCycle}</Badge>
            <Badge
              variant={
                ['REGULAR', 'TERCIO_SUPERIOR', 'QUINTO_SUPERIOR', 'INGRESANTE'].includes(data.condition ?? '')
                  ? 'success'
                  : data.condition === 'OBSERVADO' ? 'warning' : 'outline'
              }
              size="sm"
              dot
            >
              {conditionLabel(data.condition)}
            </Badge>
          </>
        }
        actions={
          <Button
            variant="secondary"
            size="sm"
            leftIcon={<Download size={15} />}
            isLoading={downloadingReport}
            onClick={downloadReport}
          >
            Reporte PDF
          </Button>
        }
        stats={[
          { label: 'Promedio ponderado', value: data.weightedAverage },
          { label: 'Créditos aprobados', value: data.approvedCredits },
          {
            label: data.courses.length === 1 ? 'Curso matriculado' : 'Cursos matriculados',
            value: data.courses.length,
          },
          {
            label: 'Asistencia global',
            value: currentAttendance == null ? '—' : `${currentAttendance}%`,
          },
        ]}
      />

        <div className="student-workspace__content">
          {view === 'resumen' && (
            <>
      {data.courses.length > 0 && (
        alerts.length > 0 ? (
          <section className="glass-panel student-panel" aria-label="Alertas académicas">
            <SectionHeader
              compact
              icon={<AlertTriangle size={18} />}
              eyebrow="Atención"
              title="Alertas académicas"
              description="Aspectos del periodo que conviene revisar."
              aside={
                <Badge
                  variant={alerts.some((alert) => alert.tone === 'danger')
                    ? 'danger'
                    : alerts.some((alert) => alert.tone === 'warning') ? 'warning' : 'info'}
                  size="sm"
                >
                  {alerts.length} {alerts.length === 1 ? 'alerta' : 'alertas'}
                </Badge>
              }
            />
            <ul className="student-alert-list">
              {alerts.map((alert) => (
                <li className={`student-alert is-${alert.tone}`} key={alert.id}>
                  <strong>{alert.title}</strong>
                  <span>{alert.detail}</span>
                </li>
              ))}
            </ul>
          </section>
        ) : (
          <div className="student-alert-success glass-panel">
            <CheckCircle2 size={20} aria-hidden="true" />
            <div>
              <strong>Sin alertas académicas</strong>
              <span>Tu promedio y asistencia están dentro de los parámetros esperados.</span>
            </div>
          </div>
        )
      )}

      <section className="glass-panel student-panel" aria-label="Resumen del periodo">
        <SectionHeader
          compact
          icon={<LayoutDashboard size={18} />}
          eyebrow="Resumen"
          title="Tu periodo en un vistazo"
          description="Accesos rápidos a lo que tienes pendiente."
          aside={<Badge variant="outline" size="sm">{data.periodCode ?? 'Periodo actual'}</Badge>}
        />
        <div className="student-overview-grid">
          <button type="button" className="student-overview-card" onClick={() => changeView('trabajo')}>
            <span className="student-overview-card__icon"><ClipboardList size={20} /></span>
            <strong>{pendingTasks}</strong>
            <span>{pendingTasks === 1 ? 'tarea pendiente' : 'tareas pendientes'}</span>
            <small>{upcomingTasks[0]?.title ?? 'Sin entregas próximas'}</small>
          </button>
          <button type="button" className="student-overview-card" onClick={() => changeView('bandeja')}>
            <span className="student-overview-card__icon"><Inbox size={20} /></span>
            <strong>{unreadAnnouncements + unreadNotifications + unreadMessages}</strong>
            <span>novedades sin leer</span>
            <small>{unreadAnnouncements} comunicados · {unreadNotifications} notificaciones · {unreadMessages} mensajes</small>
          </button>
          <button type="button" className="student-overview-card" onClick={() => changeView('servicios')}>
            <span className="student-overview-card__icon"><FileText size={20} /></span>
            <strong>{pendingRequests}</strong>
            <span>solicitudes en revisión</span>
            <small>{account?.overdueCount ? `${account.overdueCount} pago(s) vencido(s)` : 'Estado de cuenta al día'}</small>
          </button>
          <button type="button" className="student-overview-card" onClick={() => changeView('calendario')}>
            <span className="student-overview-card__icon"><CalendarDays size={20} /></span>
            <strong>{upcomingEvents[0] ? formatDate(upcomingEvents[0].date) : '—'}</strong>
            <span>próximo evento</span>
            <small>{upcomingEvents[0]?.title ?? 'Sin eventos próximos'}</small>
          </button>
        </div>
      </section>

      <div className="student-resumen-grid">
        <section className="glass-panel student-panel" aria-label="Próximas entregas">
          <SectionHeader
            compact
            icon={<ClipboardList size={18} />}
            eyebrow="Entregas"
            title="Próximas entregas"
            description="Tareas pendientes ordenadas por fecha límite."
            aside={
              <Button
                size="sm"
                variant="ghost"
                rightIcon={<ArrowRight size={14} />}
                onClick={() => changeView('trabajo')}
              >
                Ver todo
              </Button>
            }
          />
          {courseworkLoading ? (
            <LoadingSpinner message="Cargando entregas..." />
          ) : upcomingTasks.length === 0 ? (
            <EmptyState
              compact
              icon={<CheckCircle2 size={22} />}
              title="Sin entregas pendientes"
              description="No tienes tareas por entregar en este momento."
              action={(
                <Button size="sm" variant="ghost" onClick={() => changeView('trabajo')}>
                  Ver trabajo del curso
                </Button>
              )}
            />
          ) : (
            <ul className="student-agenda-list">
              {upcomingTasks.map((task) => {
                const overdue = task.dueDate < todayISO;
                return (
                  <li className="student-agenda-item" key={task.id}>
                    <span className={`student-agenda-item__date${overdue ? ' is-overdue' : ''}`}>
                      <strong>{formatDate(task.dueDate)}</strong>
                      <small>{overdue ? 'Vencida' : 'Entrega'}</small>
                    </span>
                    <div className="student-agenda-item__body">
                      <strong>{task.title}</strong>
                      <span>{task.courseCode}-{task.sectionCode} · {task.courseName}</span>
                    </div>
                    <Button
                      size="sm"
                      variant="secondary"
                      onClick={() => openTaskSubmission(task)}
                    >
                      Entregar
                    </Button>
                  </li>
                );
              })}
            </ul>
          )}
        </section>

        <section className="glass-panel student-panel" aria-label="Próximos eventos">
          <SectionHeader
            compact
            icon={<CalendarClock size={18} />}
            eyebrow="Agenda"
            title="Próximos eventos"
            description="Evaluaciones, entregas y fechas administrativas."
            aside={
              <Button
                size="sm"
                variant="ghost"
                rightIcon={<ArrowRight size={14} />}
                onClick={() => changeView('calendario')}
              >
                Ver calendario
              </Button>
            }
          />
          {upcomingEvents.length === 0 ? (
            <EmptyState
              compact
              icon={<CalendarDays size={22} />}
              title="Sin eventos próximos"
              description="Cuando se publiquen nuevas fechas, aparecerán aquí."
            />
          ) : (
            <ul className="student-agenda-list">
              {upcomingEvents.map((event) => (
                <li className="student-agenda-item" key={event.id}>
                  <span className="student-agenda-item__date">
                    <strong>{formatDate(event.date)}</strong>
                    <small>{CALENDAR_TYPE_LABELS[event.type] ?? event.type}</small>
                  </span>
                  <div className="student-agenda-item__body">
                    <strong>{event.title}</strong>
                    <span>{event.detail}</span>
                  </div>
                  <Badge
                    variant={
                      event.type === 'EVALUACION'
                        ? 'info'
                        : event.type === 'TAREA'
                          ? 'warning'
                          : event.type === 'MATRICULA'
                            ? 'success'
                            : 'outline'
                    }
                    size="sm"
                  >
                    {CALENDAR_TYPE_LABELS[event.type] ?? event.type}
                  </Badge>
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>
            </>
          )}

          {view === 'bandeja' && (
            <section className="glass-panel student-panel" aria-label="Bandeja académica">
              <SectionHeader
                compact
                icon={<Inbox size={18} />}
                eyebrow="Bandeja"
                title="Comunicados, notificaciones y mensajes"
                description="Avisos de tus cursos, novedades de tu actividad y conversaciones con tus docentes."
                aside={
                  <Badge variant={unreadAnnouncements + unreadNotifications + unreadMessages > 0 ? 'warning' : 'outline'} size="sm">
                    {unreadAnnouncements + unreadNotifications + unreadMessages > 0
                      ? `${unreadAnnouncements + unreadNotifications + unreadMessages} sin leer`
                      : 'Todo leído'}
                  </Badge>
                }
              />
              <div className="student-inbox">
                <div className="student-inbox__tabs" role="tablist" aria-label="Bandeja del estudiante">
                  <button
                    type="button"
                    role="tab"
                    id={INBOX_TAB_IDS.comunicados}
                    aria-controls={INBOX_PANEL_IDS.comunicados}
                    aria-selected={inboxTab === 'comunicados'}
                    tabIndex={inboxTab === 'comunicados' ? 0 : -1}
                    className={`student-inbox-tab${inboxTab === 'comunicados' ? ' is-active' : ''}`}
                    onClick={() => changeInboxTab('comunicados')}
                    onKeyDown={(event) => handleInboxTabKeyDown(event, 'comunicados')}
                  >
                    <span className="student-inbox-tab__icon" aria-hidden="true">
                      <Megaphone size={17} />
                    </span>
                    <span className="student-inbox-tab__body">
                      <span className="student-inbox-tab__label">Comunicados</span>
                      <span className="student-inbox-tab__hint">
                        {unreadAnnouncements > 0
                          ? `${unreadAnnouncements} sin leer`
                          : announcements.length > 0
                            ? `${announcements.length} publicados`
                            : 'Sin novedades'}
                      </span>
                    </span>
                    {announcements.length > 0 && (
                      <span className="student-inbox-tab__count">{announcements.length}</span>
                    )}
                  </button>
                  <button
                    type="button"
                    role="tab"
                    id={INBOX_TAB_IDS.notificaciones}
                    aria-controls={INBOX_PANEL_IDS.notificaciones}
                    aria-selected={inboxTab === 'notificaciones'}
                    tabIndex={inboxTab === 'notificaciones' ? 0 : -1}
                    className={`student-inbox-tab${inboxTab === 'notificaciones' ? ' is-active' : ''}`}
                    onClick={() => changeInboxTab('notificaciones')}
                    onKeyDown={(event) => handleInboxTabKeyDown(event, 'notificaciones')}
                  >
                    <span className="student-inbox-tab__icon" aria-hidden="true">
                      <Inbox size={17} />
                    </span>
                    <span className="student-inbox-tab__body">
                      <span className="student-inbox-tab__label">Notificaciones</span>
                      <span className="student-inbox-tab__hint">
                        {unreadNotifications > 0
                          ? `${unreadNotifications} sin leer`
                          : notifications.length > 0
                            ? 'Todo leído'
                            : 'Sin novedades'}
                      </span>
                    </span>
                    {notifications.length > 0 && (
                      <span className="student-inbox-tab__count">
                        {unreadNotifications > 0 ? unreadNotifications : notifications.length}
                      </span>
                    )}
                  </button>
                  <button
                    type="button"
                    role="tab"
                    id={INBOX_TAB_IDS.mensajes}
                    aria-controls={INBOX_PANEL_IDS.mensajes}
                    aria-selected={inboxTab === 'mensajes'}
                    tabIndex={inboxTab === 'mensajes' ? 0 : -1}
                    className={`student-inbox-tab${inboxTab === 'mensajes' ? ' is-active' : ''}`}
                    onClick={() => changeInboxTab('mensajes')}
                    onKeyDown={(event) => handleInboxTabKeyDown(event, 'mensajes')}
                  >
                    <span className="student-inbox-tab__icon" aria-hidden="true">
                      <MessageSquare size={17} />
                    </span>
                    <span className="student-inbox-tab__body">
                      <span className="student-inbox-tab__label">Mensajes</span>
                      <span className="student-inbox-tab__hint">
                        {unreadMessages > 0
                          ? `${unreadMessages} sin leer`
                          : conversations.length > 0
                            ? `${conversations.length} conversaciones`
                            : 'Sin conversaciones'}
                      </span>
                    </span>
                    {conversations.length > 0 && (
                      <span className="student-inbox-tab__count">
                        {unreadMessages > 0 ? unreadMessages : conversations.length}
                      </span>
                    )}
                  </button>
                </div>
                <div className="student-inbox__panels">
              <div
                id={INBOX_PANEL_IDS.comunicados}
                role="tabpanel"
                aria-labelledby={INBOX_TAB_IDS.comunicados}
                hidden={inboxTab !== 'comunicados'}
              >
                {announcementsLoading ? (
                  <LoadingSpinner message="Cargando comunicados..." />
                ) : (
                  <StudentAnnouncementsPanel
                    announcements={announcements}
                    onMarkRead={markAnnouncementRead}
                    onMarkAllRead={markAllAnnouncementsRead}
                    markingId={markingAnnouncementId}
                    markingAll={markingAllAnnouncements}
                  />
                )}
              </div>
              <div
                id={INBOX_PANEL_IDS.notificaciones}
                role="tabpanel"
                aria-labelledby={INBOX_TAB_IDS.notificaciones}
                hidden={inboxTab !== 'notificaciones'}
              >
                <StudentNotificationsPanel
                  notifications={notifications}
                  loading={notificationsLoading}
                  markingId={markingNotificationId}
                  onMarkRead={markNotification}
                  onMarkAll={markAllNotifications}
                />
              </div>
              <div
                id={INBOX_PANEL_IDS.mensajes}
                role="tabpanel"
                aria-labelledby={INBOX_TAB_IDS.mensajes}
                hidden={inboxTab !== 'mensajes'}
              >
                <MessagesPanel
                  conversations={conversations}
                  selectedKey={selectedConversationKey}
                  onSelect={(conversation) => selectStudentConversation(conversation)}
                  messages={messages}
                  currentRole="ESTUDIANTE"
                  loadingConversations={conversationsLoading}
                  loadingMessages={messagesLoading}
                  sending={messageSending}
                  onSend={sendStudentMessage}
                  onSendAttachment={sendStudentAttachment}
                  onDownloadAttachment={downloadMessageAttachment}
                  sendingAttachment={messageAttachmentSending}
                />
              </div>
                </div>
              </div>
            </section>
          )}

      {view === 'trabajo' && (
      <section className="glass-panel student-panel" aria-label="Materiales y tareas de los cursos">
        <SectionHeader
          compact
          icon={<BookOpen size={18} />}
          eyebrow="Trabajo del curso"
          title="Materiales y tareas"
          description="Recursos publicados por tus docentes y tareas pendientes de entrega."
          aside={
            <Badge variant={pendingTasks > 0 ? 'warning' : 'outline'} size="sm">
              {pendingTasks > 0
                ? `${pendingTasks} ${pendingTasks === 1 ? 'tarea pendiente' : 'tareas pendientes'}`
                : `${coursework.tasks.length} ${coursework.tasks.length === 1 ? 'tarea' : 'tareas'}`}
            </Badge>
          }
        />
        {courseworkLoading ? (
          <LoadingSpinner message="Cargando materiales y tareas..." />
        ) : (
          <StudentCourseworkPanel
            coursework={coursework}
            onSubmit={openTaskSubmission}
            onDownloadMaterial={downloadMaterialAttachment}
            onDownloadSubmission={downloadSubmissionAttachment}
            submittingId={taskToSubmit?.id ?? null}
          />
        )}
      </section>
      )}

      {view === 'servicios' && (
        <section className="glass-panel student-panel" aria-label="Servicios académicos">
          <SectionHeader
            compact
            icon={<FileText size={18} />}
            eyebrow="Servicios"
            title="Trámites y gestión académica"
            description="Constancias, solicitudes, evaluación docente y estado de cuenta."
            aside={
              <Badge variant={pendingRequests > 0 ? 'warning' : 'outline'} size="sm">
                {pendingRequests > 0 ? `${pendingRequests} en revisión` : 'Al día'}
              </Badge>
            }
          />
          <StudentServicesPanel
            requests={requests}
            courses={data.courses}
            loading={requestsLoading}
            downloading={downloadingEnrollment}
            cancelingId={cancelingRequestId}
            onDownloadEnrollment={downloadEnrollmentCertificate}
            onCancel={cancelStudentRequest}
            onCreateRequest={createStudentRequest}
            onGoToCourses={() => changeView('cursos')}
            evaluations={teacherEvaluations}
            evaluationsLoading={teacherEvaluationsLoading}
            savingEvaluationSectionId={savingEvaluationSectionId}
            onSaveEvaluation={saveTeacherEvaluation}
            account={account}
            accountLoading={accountLoading}
          />
        </section>
      )}

      {view === 'cursos' && (
      <section className="glass-panel student-panel" aria-label="Cursos del periodo">
        <SectionHeader
          compact
          icon={<BookOpen size={18} />}
          eyebrow="Cursos"
          title="Cursos del periodo"
          description="Consulta el promedio, la asistencia y las evaluaciones de cada curso."
          aside={
            <Badge variant="outline" size="sm">
              {data.courses.length} {data.courses.length === 1 ? 'curso' : 'cursos'}
            </Badge>
          }
        />

        {data.courses.length === 0 ? (
          <EmptyState
            compact
            icon={<BookOpen size={22} />}
            title="Sin cursos matriculados"
            description="Cuando tengas una matrícula activa, aquí verás tus cursos, asistencia y promedio."
          />
        ) : (
          <div className="student-course-grid">
            {data.courses.map((course, index) => {
              const rate = attendanceRate(course);
              const summary = courseAverage(course);
              const status = courseAverageStatus(course, summary);
              const averageHint = summary.kind === 'partial'
                ? `Parcial · ${summary.gradedWeight}% del peso`
                : status.label;
              const closed = course.actaStatus === 'CERRADA';
              const cardId = `student-course-${index}`;

              return (
                <article
                  key={`${course.periodCode}-${course.courseCode}-${course.sectionCode}`}
                  className="student-course-card"
                  aria-labelledby={cardId}
                >
                  <div className="student-course-card__head">
                    <div className="student-course-card__identity">
                      <span className="student-course-card__code">{course.courseCode}</span>
                      <h3 className="student-course-card__title" id={cardId}>{course.courseName}</h3>
                      <p className="student-course-card__meta">
                        Sección {course.sectionCode} · {course.credits} créditos
                      </p>
                      {(course.teacherName || course.schedule) && (
                        <p className="student-course-card__meta student-course-card__meta--muted">
                          {course.teacherName && <span>{course.teacherName}</span>}
                          {course.teacherName && course.schedule && <span aria-hidden="true">·</span>}
                          {course.schedule && <span>{course.schedule}</span>}
                        </p>
                      )}
                    </div>
                    <Badge variant={closed ? 'success' : 'warning'} size="sm" dot>
                      {closed ? 'Acta cerrada' : 'Acta abierta'}
                    </Badge>
                  </div>

                  <div className="student-course-card__metrics">
                    <div className="student-course-card__metric">
                      <span className="student-course-card__metric-label">Promedio</span>
                      <strong className={`student-course-card__metric-value is-${status.tone}`}>
                        {summary.value == null ? '—' : summary.value}
                      </strong>
                      <span className={`student-course-card__metric-hint is-${status.tone}`}>
                        {averageHint}
                      </span>
                    </div>
                    <div className="student-course-card__metric">
                      <span className="student-course-card__metric-label">Asistencia</span>
                      <strong className="student-course-card__metric-value">
                        {rate == null ? '—' : `${rate}%`}
                      </strong>
                      <span className="student-course-card__metric-hint">
                        {course.present} P · {course.absent} A · {course.late} T
                      </span>
                    </div>
                  </div>

                  <div
                    className="student-course-card__bar"
                    role="progressbar"
                    aria-label={`Asistencia de ${course.courseName}`}
                    aria-valuemin={0}
                    aria-valuemax={100}
                    aria-valuenow={rate ?? 0}
                    aria-valuetext={rate == null ? 'Sin registros de asistencia' : `${rate}% de asistencia`}
                  >
                    <span style={{ width: `${rate ?? 0}%` }} />
                  </div>

                  <div className="student-course-card__footer">
                    <span className="student-course-card__count">
                      {course.grades.length} {course.grades.length === 1 ? 'evaluación' : 'evaluaciones'}
                    </span>
                    <div className="student-course-card__actions">
                      <Button
                        size="sm"
                        variant="ghost"
                        leftIcon={<CalendarDays size={14} />}
                        onClick={() => openAttendance(course)}
                        aria-label={`Ver asistencia de ${course.courseName}`}
                      >
                        Asistencia
                      </Button>
                      <Button
                        size="sm"
                        variant="secondary"
                        leftIcon={<ClipboardCheck size={14} />}
                        onClick={() => setSelected(course)}
                        aria-label={`Ver evaluaciones de ${course.courseName}`}
                      >
                        Ver evaluaciones
                      </Button>
                    </div>
                  </div>
                </article>
              );
            })}
          </div>
        )}
      </section>
      )}

      {view === 'horario' && (
        <section className="glass-panel student-panel" aria-label="Horario semanal">
          <SectionHeader
            compact
            icon={<CalendarDays size={18} />}
            eyebrow="Semana"
            title="Horario semanal"
            description="Clases programadas para el periodo vigente."
            aside={
              <Badge variant="outline" size="sm">
                {scheduleEntries.length} {scheduleEntries.length === 1 ? 'bloque' : 'bloques'}
              </Badge>
            }
          />
          <StudentSchedulePanel entries={scheduleEntries} />
        </section>
      )}

      {view === 'evaluaciones' && (
        <section className="glass-panel student-panel" aria-label="Evaluaciones del periodo">
          <SectionHeader
            compact
            icon={<ClipboardCheck size={18} />}
            eyebrow="Evaluaciones"
            title="Calendario de evaluaciones"
            description="Fechas, pesos y estado de las evaluaciones."
            aside={
              <Badge variant="outline" size="sm">
                {evaluationCount} {evaluationCount === 1 ? 'evaluación' : 'evaluaciones'}
              </Badge>
            }
          />
          <StudentEvaluationsPanel courses={data.courses} />
        </section>
      )}

      {view === 'calendario' && (
        <section className="glass-panel student-panel" aria-label="Calendario académico">
          <SectionHeader
            compact
            icon={<CalendarDays size={18} />}
            eyebrow="Calendario"
            title="Calendario académico"
            description="Evaluaciones, entregas y fechas administrativas del periodo."
            aside={
              <Badge variant="outline" size="sm">
                {data.periodCode ?? 'Periodo vigente'}
              </Badge>
            }
          />
          <StudentCalendarPanel events={calendarEvents} />
        </section>
      )}

      {view === 'malla' && (
      <div className="student-trajectory-grid">
      {data.plan && (
        <section className="glass-panel student-panel" aria-label="Malla curricular">
          <SectionHeader
            compact
            icon={<Layers size={18} />}
            eyebrow="Plan de estudios"
            title="Malla curricular"
            description={data.plan.name}
            aside={<Badge variant="outline" size="sm">{data.plan.progressPercent}% de avance</Badge>}
          />
          <StudentPlanPanel plan={data.plan} />
        </section>
      )}

      {evolution.length > 0 && (
        <section className="glass-panel student-panel" aria-label="Evolución del promedio">
          <SectionHeader
            compact
            icon={<TrendingUp size={18} />}
            eyebrow="Rendimiento"
            title="Evolución del promedio"
            description="Promedio de los cursos con nota registrada en cada periodo."
            aside={<Badge variant="outline" size="sm">{evolution.length} {evolution.length === 1 ? 'periodo' : 'periodos'}</Badge>}
          />
          <div
            className="student-evolution"
            role="list"
            tabIndex={0}
            aria-label="Evolución del promedio por periodo"
          >
            {evolution.map((point) => (
              <div className="student-evolution__item" role="listitem" key={point.period}>
                <span className="student-evolution__value">{point.average}</span>
                <div className="student-evolution__track" aria-hidden="true">
                  <span style={{ height: `${Math.min(100, (point.average / 20) * 100)}%` }} />
                </div>
                <span className="student-evolution__period">{point.period}</span>
              </div>
            ))}
          </div>
          <p className="student-evolution__caption">
            {evolution.length === 1
              ? 'Aún no hay periodos anteriores con nota para comparar.'
              : 'Escala de 0 a 20 · Se muestran los últimos periodos con nota.'}
          </p>
        </section>
      )}

      </div>
      )}

      {view === 'historial' && (
      <section className="glass-panel student-panel" aria-label="Historial académico">
        <SectionHeader
          compact
          icon={<History size={18} />}
          eyebrow="Registros"
          title="Historial académico"
          description="Matrículas de todos los periodos, incluidas las retiradas."
          aside={
            <Badge variant="outline" size="sm">
              {history.length} {history.length === 1 ? 'registro' : 'registros'}
            </Badge>
          }
        />

        {history.length > 0 && (
          <div className="history-overview">
            <div className="history-overview__card">
              <span className="history-overview__icon"><CalendarDays size={17} /></span>
              <div>
                <strong>{historyPeriods.length}</strong>
                <span>{historyPeriods.length === 1 ? 'periodo' : 'periodos'}</span>
              </div>
            </div>
            <div className="history-overview__card">
              <span className="history-overview__icon"><BookOpen size={17} /></span>
              <div>
                <strong>{history.length}</strong>
                <span>{history.length === 1 ? 'curso' : 'cursos'}</span>
              </div>
            </div>
            <div className="history-overview__card">
              <span className="history-overview__icon"><TrendingUp size={17} /></span>
              <div>
                <strong>{data?.weightedAverage ?? '—'}</strong>
                <span>promedio ponderado</span>
              </div>
            </div>
            <div className="history-overview__card">
              <span className="history-overview__icon"><Layers size={17} /></span>
              <div>
                <strong>{historyCredits}</strong>
                <span>créditos registrados</span>
              </div>
            </div>
          </div>
        )}

        {history.length > 0 && (
          <div className="history-toolbar">
            <div className="search-box">
              <Search size={15} color="var(--text-muted)" aria-hidden="true" />
              <input
                type="search"
                value={historyQuery}
                onChange={(event) => setHistoryQuery(event.target.value)}
                placeholder="Buscar por curso o código..."
                aria-label="Buscar curso en el historial"
              />
            </div>
            <Select
              className="field-select"
              aria-label="Filtrar historial por periodo"
              value={historyPeriod}
              onChange={(event) => setHistoryPeriod(event.target.value)}
            >
              <option value="ALL">Todos los periodos</option>
              {historyPeriods.map((period) => (
                <option key={period} value={period}>{period}</option>
              ))}
            </Select>
            {(historyPeriod !== 'ALL' || historyQuery) && (
              <Button
                variant="ghost"
                size="sm"
                onClick={() => {
                  setHistoryPeriod('ALL');
                  setHistoryQuery('');
                }}
              >
                Limpiar filtros
              </Button>
            )}
          </div>
        )}

        {historyLoading ? (
          <LoadingSpinner message="Consultando historial académico..." />
        ) : history.length === 0 ? (
          <div className="history-empty">
            <History size={22} aria-hidden="true" />
            <strong>Sin historial registrado</strong>
            <span>Aún no tienes matrículas en el sistema.</span>
          </div>
        ) : historyByPeriod.length === 0 ? (
          <div className="history-empty">
            <Search size={22} aria-hidden="true" />
            <strong>Sin coincidencias</strong>
            <span>Prueba con otro periodo o término de búsqueda.</span>
            <Button
              variant="ghost"
              size="sm"
              onClick={() => {
                setHistoryPeriod('ALL');
                setHistoryQuery('');
              }}
            >
              Limpiar filtros
            </Button>
          </div>
        ) : (
          historyByPeriod.map(([period, courses]) => {
            const average = periodAverage(courses);
            const credits = courses.reduce((sum, course) => sum + (course.credits ?? 0), 0);

            return (
              <section key={period} className="history-period" aria-label={`Periodo ${period}`}>
                <div className="history-period__head">
                  <div className="history-period__title">
                    <span className="history-period__label">Periodo {period}</span>
                    <span className="history-period__meta">
                      {courses.length} {courses.length === 1 ? 'curso' : 'cursos'}
                    </span>
                  </div>
                  <div className="history-period__summary">
                    <span>Promedio <strong>{average == null ? '—' : average}</strong></span>
                    <span>Créditos <strong>{credits}</strong></span>
                  </div>
                </div>

                <p className="table-scroll-hint">Desliza para ver más columnas →</p>
                <div
                  className="data-table-wrap"
                  role="region"
                  aria-label={`Cursos del periodo ${period}`}
                  tabIndex={0}
                >
                  <table className="data-table data-table--stack">
                    <colgroup>
                      <col style={{ width: '25%' }} />
                      <col style={{ width: '7%' }} />
                      <col style={{ width: '12%' }} />
                      <col style={{ width: '8%' }} />
                      <col style={{ width: '10%' }} />
                      <col style={{ width: '10%' }} />
                      <col style={{ width: '12%' }} />
                      <col style={{ width: '16%' }} />
                    </colgroup>
                    <thead>
                      <tr>
                        <th>Curso</th>
                        <th>Sección</th>
                        <th>Matrícula</th>
                        <th>Créditos</th>
                        <th>Estado</th>
                        <th>Acta</th>
                        <th>Promedio</th>
                        <th style={{ textAlign: 'center' }}>Detalle</th>
                      </tr>
                    </thead>
                    <tbody>
                      {courses.map((course) => {
                        const summary = courseAverage(course);
                        const status = courseAverageStatus(course, summary);

                        return (
                          <tr key={`${course.periodCode}-${course.courseCode}-${course.sectionCode}-${course.status}`}>
                            <td><span className="cell-mono">{course.courseCode}</span> · {course.courseName}</td>
                            <td>{course.sectionCode}</td>
                            <td>{formatDate(course.enrollmentDate)}</td>
                            <td>{course.credits}</td>
                            <td>
                              <Badge variant={course.status === 'MATRICULADO' ? 'success' : 'outline'} size="sm">
                                {course.status === 'MATRICULADO' ? 'Matriculado' : 'Retirado'}
                              </Badge>
                            </td>
                            <td>
                              <Badge variant={course.actaStatus === 'CERRADA' ? 'success' : 'warning'} size="sm" dot>
                                {course.actaStatus === 'CERRADA' ? 'Cerrada' : 'Abierta'}
                              </Badge>
                            </td>
                            <td>
                              {summary.value == null ? '—' : (
                                <Badge variant={status.tone === 'danger' ? 'danger' : status.tone === 'success' ? 'success' : 'primary'} size="sm">
                                  {summary.value} · {status.label}
                                </Badge>
                              )}
                            </td>
                            <td style={{ textAlign: 'center' }}>
                              <button
                                type="button"
                                className="action-btn primary"
                                title="Ver notas"
                                aria-label={`Ver notas de ${course.courseCode}`}
                                onClick={() => setSelected(course)}
                              >
                                <ClipboardCheck size={15} />
                              </button>
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              </section>
            );
          })
        )}
      </section>
      )}

      </div>

      {selected && (
        <Modal
          title={selected.courseName}
          subtitle={`${selected.periodCode} · Sección ${selected.sectionCode} · ${selected.credits} créditos`}
          icon={<ClipboardCheck size={20} />}
          maxWidth="780px"
          onClose={() => setSelected(null)}
        >
          <CourseDetailPanel
            course={selected}
            onDownload={() => downloadConstancia(selected)}
            downloading={downloadingPdf}
            minimumGrade={data.minimumGrade ?? 12}
            reviewRequests={reviewRequests}
            onRequestReview={openReviewRequest}
            onOpenRubric={(evaluationId) => {
              const grade = selected.grades.find((item) => item.evaluationId === evaluationId);
              void openRubric(evaluationId, grade?.evaluationName);
            }}
          />
        </Modal>
      )}
      {reviewTarget && (
        <Modal
          title="Solicitar revisión de nota"
          subtitle={`${reviewTarget.evaluationName} · ${selected?.courseCode ?? ''} ${selected?.courseName ?? ''}`}
          icon={<ClipboardCheck size={20} />}
          maxWidth="560px"
          isDirty={reviewReason.trim().length > 0}
          onClose={() => setReviewTarget(null)}
        >
          <form className="modal-form" onSubmit={submitReviewRequest}>
            {reviewError && (
              <div className="form-error-banner" role="alert">
                <AlertTriangle size={15} />
                <span>{reviewError}</span>
              </div>
            )}
            <p className="section-callout is-info" style={{ margin: 0 }}>
              El docente revisará tu solicitud. Si la aprueba, el cambio se enviará a coordinación antes de
              modificar la nota.
            </p>
            <div className="section-summary-grid">
              <div className="section-summary-card">
                <span>Nota registrada</span>
                <strong>{reviewTarget.score ?? '—'}</strong>
                <small>de {reviewTarget.maxScore} puntos</small>
              </div>
              <div className="section-summary-card">
                <span>Peso</span>
                <strong>{reviewTarget.weight}%</strong>
                <small>Dentro del curso</small>
              </div>
            </div>
            <div className="field">
              <label className="field-label" htmlFor="student-review-reason">Motivo de la revisión</label>
              <textarea
                id="student-review-reason"
                style={{ ...academicInputStyle, minHeight: '120px', resize: 'vertical' }}
                value={reviewReason}
                onChange={(event) => setReviewReason(event.target.value)}
                maxLength={1000}
                rows={4}
                placeholder="Explica qué nota o criterio consideras que debe revisarse."
                data-autofocus
                required
              />
              <span className="field-hint">{reviewReason.length}/1000 caracteres</span>
            </div>
            <div className="modal-form-footer">
              <Button type="button" variant="secondary" onClick={() => setReviewTarget(null)}>
                Cancelar
              </Button>
              <Button type="submit" isLoading={reviewSaving}>
                Enviar solicitud
              </Button>
            </div>
          </form>
        </Modal>
      )}
      {rubricOpen && (
        <Modal
          title="Rúbrica de evaluación"
          subtitle={rubricEvaluationName}
          icon={<ClipboardList size={20} />}
          maxWidth="760px"
          onClose={() => {
            setRubricOpen(false);
            setRubric(null);
            setRubricError(null);
          }}
        >
          {rubricLoading ? (
            <LoadingSpinner message="Cargando rúbrica..." />
          ) : rubricError ? (
            <p className="form-error" role="alert">{rubricError}</p>
          ) : rubric ? (
            <>
              <div className="section-summary-grid">
                <div className="section-summary-card">
                  <span>Nota final</span>
                  <strong>{rubric.finalScore == null ? '—' : rubric.finalScore}</strong>
                  <small>Escala 0 a 20</small>
                </div>
                <div className="section-summary-card">
                  <span>Criterios</span>
                  <strong>{rubric.criteria.length}</strong>
                  <small>{rubric.criteria.filter((item) => item.score != null).length} puntuados</small>
                </div>
                <div className="section-summary-card">
                  <span>Competencias</span>
                  <strong>{rubric.competencies.length}</strong>
                  <small>Evaluadas en esta rúbrica</small>
                </div>
              </div>

              {rubric.observation && (
                <p className="course-detail__note is-open">
                  Observación: {rubric.observation}
                </p>
              )}

              {rubric.criteria.length === 0 ? (
                <EmptyState
                  compact
                  icon={<ClipboardList size={22} />}
                  title="Sin rúbrica registrada"
                  description="El docente todavía no configuró criterios para esta evaluación."
                />
              ) : (
                <ul className="grade-list">
                  {rubric.criteria.map((criterion) => (
                    <li className="grade-item" key={criterion.criterionId}>
                      <div className="grade-item__info">
                        <span className="grade-item__name">{criterion.name}</span>
                        <span className="grade-item__meta">
                          <span>{criterion.competency || 'Sin competencia'}</span>
                          <span>Peso {criterion.weight}%</span>
                        </span>
                        {criterion.description && (
                          <span className="grade-item__observation">{criterion.description}</span>
                        )}
                      </div>
                      <div className="grade-item__score">
                        <span className="grade-item__value">
                          {criterion.score == null ? '—' : criterion.score}
                        </span>
                        <span className="grade-item__max">/ 20</span>
                        <span className="grade-item__bar" aria-hidden="true">
                          <span style={{ width: `${criterion.score == null ? 0 : (criterion.score / 20) * 100}%` }} />
                        </span>
                      </div>
                      <div className="grade-item__status">
                        <Badge variant={criterion.score == null ? 'outline' : 'primary'} size="sm">
                          {criterion.score == null ? 'Pendiente' : 'Puntuado'}
                        </Badge>
                      </div>
                    </li>
                  ))}
                </ul>
              )}

              {rubric.competencies.length > 0 && (
                <>
                  <div className="course-detail__head">
                    <div>
                      <h4 className="course-detail__title">Resumen por competencia</h4>
                      <p className="course-detail__subtitle">
                        Promedio ponderado de los criterios de cada competencia (escala 0-20).
                      </p>
                    </div>
                  </div>
                  <div className="section-summary-grid">
                    {rubric.competencies.map((competency) => (
                      <div className="section-summary-card" key={competency.competency}>
                        <span>{competency.competency}</span>
                        <strong>{competency.average == null ? '—' : competency.average}</strong>
                        <small>Peso {competency.weight}%</small>
                      </div>
                    ))}
                  </div>
                </>
              )}
            </>
          ) : null}
        </Modal>
      )}
      {attendanceCourse && (
        <Modal
          title={`Asistencia · ${attendanceCourse.courseName}`}
          subtitle={`${attendanceCourse.periodCode} · Sección ${attendanceCourse.sectionCode}`}
          icon={<CalendarDays size={20} />}
          maxWidth="640px"
          onClose={() => setAttendanceCourse(null)}
        >
          {attendanceLoading ? (
            <LoadingSpinner message="Consultando asistencia..." />
          ) : (
            <StudentAttendancePanel
              records={attendanceRecords}
              onJustify={openJustification}
              onDownloadJustification={downloadJustificationAttachment}
            />
          )}
        </Modal>
      )}
      {taskToSubmit && (
        <Modal
          title={taskToSubmit.submission ? 'Actualizar entrega' : 'Entregar tarea'}
          subtitle={`${taskToSubmit.courseCode}-${taskToSubmit.sectionCode} · ${taskToSubmit.title}`}
          icon={<ClipboardCheck size={20} />}
          maxWidth="580px"
          onClose={() => setTaskToSubmit(null)}
        >
          <form className="modal-form" onSubmit={submitTaskSubmission}>
            <p className="coursework-hint">
              Fecha límite: {formatDate(taskToSubmit.dueDate)} · Puntaje máximo: {taskToSubmit.maxScore}
            </p>
            <div className="field">
              <label className="field-label" htmlFor="submission-content">Contenido de la entrega</label>
              <textarea
                id="submission-content"
                style={{ ...academicInputStyle, minHeight: '120px', resize: 'vertical' }}
                value={submissionContent}
                onChange={(event) => setSubmissionContent(event.target.value)}
                maxLength={2000}
                rows={5}
                placeholder="Escribe el desarrollo, comentario o resumen de tu entrega."
                data-autofocus
              />
              <span className="field-hint">{submissionContent.length}/2000 caracteres</span>
            </div>
            <div className="field">
              <label className="field-label" htmlFor="submission-link">Enlace de respaldo (opcional)</label>
              <input
                id="submission-link"
                style={academicInputStyle}
                type="url"
                value={submissionLink}
                onChange={(event) => setSubmissionLink(event.target.value)}
                maxLength={500}
                placeholder="https://drive.google.com/..."
              />
              <span className="field-hint">Puedes adjuntar un enlace a Drive, OneDrive u otro repositorio.</span>
            </div>
            <div className="field">
              <label className="field-label" htmlFor="submission-file">Archivo adjunto (opcional)</label>
              <input
                id="submission-file"
                type="file"
                className="file-input"
                accept=".pdf,.png,.jpg,.jpeg,.doc,.docx,.xls,.xlsx,.ppt,.pptx,.txt,.csv,.zip"
                onChange={(event) => {
                  setSubmissionFile(event.target.files?.[0] ?? null);
                  event.target.value = '';
                }}
              />
              <span className="field-hint">
                {submissionFile ? submissionFile.name : 'PDF, Office, imagen o ZIP. Máximo 10 MB.'}
              </span>
            </div>

            {submissionError && <p className="form-error" role="alert">{submissionError}</p>}

            <div className="modal-form-footer">
              <Button type="button" variant="secondary" onClick={() => setTaskToSubmit(null)}>
                Cancelar
              </Button>
              <Button type="submit" isLoading={submissionSaving}>
                {taskToSubmit.submission ? 'Actualizar entrega' : 'Registrar entrega'}
              </Button>
            </div>
          </form>
        </Modal>
      )}

      {justifyRecord && (
        <Modal
          title="Justificar inasistencia"
          subtitle={`${formatDate(justifyRecord.date)} · ${attendanceCourse?.courseName ?? 'Curso'}`}
          icon={<FileText size={20} />}
          maxWidth="520px"
          onClose={() => setJustifyRecord(null)}
        >
          <form className="modal-form" onSubmit={submitJustification}>
            <div className="field">
              <label className="field-label" htmlFor="justification-reason">Motivo de la justificación</label>
              <textarea
                id="justification-reason"
                style={{ ...academicInputStyle, minHeight: '110px', resize: 'vertical' }}
                value={justifyReason}
                onChange={(event) => setJustifyReason(event.target.value)}
                maxLength={500}
                rows={4}
                placeholder="Explica brevemente por qué no pudiste asistir o llegaste tarde."
                data-autofocus
                required
              />
              <span className="field-hint">{justifyReason.length}/500 caracteres</span>
            </div>

            <div className="field">
              <label className="field-label" htmlFor="justification-file">Sustento adjunto (opcional)</label>
              <input
                id="justification-file"
                type="file"
                className="file-input"
                accept=".pdf,.png,.jpg,.jpeg,.doc,.docx"
                onChange={(event) => {
                  setJustifyFile(event.target.files?.[0] ?? null);
                  event.target.value = '';
                }}
              />
              <span className="field-hint">
                {justifyFile ? justifyFile.name : 'Puedes adjuntar un PDF o imagen de sustento. Máximo 10 MB.'}
              </span>
            </div>

            {justifyError && <p className="form-error" role="alert">{justifyError}</p>}

            <div className="modal-form-footer">
              <Button type="button" variant="secondary" onClick={() => setJustifyRecord(null)}>
                Cancelar
              </Button>
              <Button type="submit" isLoading={justifySaving}>
                Enviar justificación
              </Button>
            </div>
          </form>
        </Modal>
      )}
    </div>
  );
};
