import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Select } from '../components/ui/Select';
import { useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { LoadingSpinner } from '../components/ui/LoadingSpinner';
import { Modal } from '../components/ui/Modal';
import { PageHeader } from '../components/ui/PageHeader';
import { EmptyState } from '../components/ui/EmptyState';
import { SectionHeader } from '../components/ui/SectionHeader';
import { DatePicker } from '../components/ui/DatePicker';
import { TeacherEvaluationSummary } from '../components/portal/TeacherEvaluationSummary';
import { MessagesPanel } from '../components/portal/MessagesPanel';
import { GradebookPanel } from '../components/portal/GradebookPanel';
import type { GradebookEvaluation, GradebookRow } from '../components/portal/GradebookPanel';
import { TeacherCommandPalette } from '../components/portal/TeacherCommandPalette';
import type { CommandPaletteItem } from '../components/portal/TeacherCommandPalette';
import type { ConversationMessageDto, DirectMessageDto } from '../services/messagingService';
import { messagingService } from '../services/messagingService';
import { approvalService } from '../services/approvalService';
import type { TeacherRequestDto } from '../services/approvalService';
import { useConfirm } from '../contexts/ConfirmContext';
import { useToast } from '../contexts/ToastContext';
import { portalService } from '../services/portalService';
import { rubricService } from '../services/rubricService';
import type { RubricEvaluationDto, RubricNoteDto } from '../services/rubricService';
import { reportService } from '../services/reportService';
import { fileService } from '../services/fileService';
import { academicInputStyle } from '../components/academic/AcademicUi';
import { ArrowLeft, AlertTriangle, BookOpen, CheckCircle2, ClipboardList, Download, FileDown, History, Link2, Megaphone, MessageSquare, Paperclip, Pencil, Plus, RotateCcw, Search, Star, Table2, Trash2, Undo2, Upload, UserCheck, Users } from 'lucide-react';
import type { ActaPreviewDto, GradebookChangeDto, GradebookDto, PortalAnnouncementDto, PortalMaterialDto, PortalSubmissionDto, PortalTaskDto, TeacherEvaluationDto, TeacherJustificationDto, TeacherReportHistoryDto, TeacherSectionDetailDto } from '../services/portalService';
import type { ActaDto, AttendanceDto, EvaluationDto, GradeDto } from '../services/evaluationService';
import { downloadCsv } from '../utils/csv';
import { applyGradebookScore, buildGradebookCsv, gradebookFileName } from '../utils/gradebook';
import { previewGradesImport } from '../utils/gradesImport';
import type { GradesImportPreviewRow } from '../utils/gradesImport';
import { getApiErrorMessage } from '../utils/apiErrors';
import { attendanceHistorySummary, attendanceSummary, evaluationWeight, gradesSummary } from '../utils/teacherSection';

type TabKey = 'grades' | 'gradebook' | 'attendance' | 'students' | 'messages' | 'act' | 'announcements' | 'coursework' | 'feedback';

const SECTION_TAB_KEYS: TabKey[] = [
  'grades',
  'gradebook',
  'attendance',
  'students',
  'messages',
  'act',
  'announcements',
  'coursework',
  'feedback',
];

interface DirectoryRow {
  id: number;
  code: string;
  name: string;
  email?: string | null;
  phone?: string | null;
  average: number | null;
  approved: boolean | null;
  gradedCount: number | null;
  attendanceRate: number | null;
  attendanceRecords: number;
  justificationCount: number;
  pendingJustificationCount: number;
  status: { label: string; variant: 'success' | 'danger' | 'info' | 'outline' };
}
const localTodayISO = (): string => {
  const now = new Date();
  return new Date(now.getTime() - now.getTimezoneOffset() * 60_000).toISOString().slice(0, 10);
};
const STATUSES = ['PRESENTE', 'AUSENTE', 'TARDANZA', 'JUSTIFICADO'];
const STATUS_LABELS: Record<string, string> = {
  PRESENTE: 'Presente',
  AUSENTE: 'Ausente',
  TARDANZA: 'Tardanza',
  JUSTIFICADO: 'Justificado',
};

const JUSTIFICATION_LABELS: Record<string, string> = {
  PENDIENTE: 'Pendiente',
  APROBADA: 'Aprobada',
  RECHAZADA: 'Rechazada',
};

const JUSTIFICATION_VARIANTS = {
  PENDIENTE: 'warning',
  APROBADA: 'success',
  RECHAZADA: 'danger',
} as const;

const ANNOUNCEMENT_TYPE_LABELS: Record<string, string> = {
  INFO: 'Informativo',
  AVISO: 'Aviso',
  URGENTE: 'Urgente',
};

const ANNOUNCEMENT_TYPE_VARIANTS = {
  INFO: 'info',
  AVISO: 'warning',
  URGENTE: 'danger',
} as const;

const formatPublishedAt = (value: string): string => {
  const date = new Date(value);
  return Number.isNaN(date.getTime())
    ? value
    : date.toLocaleString('es-PE', { dateStyle: 'medium', timeStyle: 'short' });
};

const formatShortDate = (value?: string | null): string => {
  if (!value) return 'Sin fecha';
  const date = new Date(`${value}T00:00:00`);
  return Number.isNaN(date.getTime())
    ? value
    : date.toLocaleDateString('es-PE', { day: '2-digit', month: 'short', year: 'numeric' });
};

const normalizeText = (value: string): string =>
  value
    .toLocaleLowerCase()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '');

interface RubricFormRow {
  key: string;
  name: string;
  description: string;
  competency: string;
  weight: string;
}

let rubricRowSequence = 0;
const nextRubricRowKey = (): string => {
  rubricRowSequence += 1;
  return `rubric-row-${rubricRowSequence}`;
};

const computeLiveFinalScore = (
  criteria: RubricNoteDto['criteria'],
  scores: Record<string, string>,
  maxScore: number
): number | null => {
  if (criteria.length === 0) return null;
  let weighted = 0;
  for (const criterion of criteria) {
    const raw = scores[String(criterion.criterionId)];
    const score = raw == null || raw === '' ? Number.NaN : Number(raw);
    if (!Number.isFinite(score)) return null;
    weighted += (score / 20) * ((Number(criterion.weight) || 0) / 100);
  }
  return Math.round(weighted * maxScore * 100) / 100;
};

const computeLiveCompetencies = (
  criteria: RubricNoteDto['criteria'],
  scores: Record<string, string>
): { competency: string; average: number | null; weight: number }[] => {
  const groups = new Map<string, { weight: number; weighted: number; scoredWeight: number }>();
  for (const criterion of criteria) {
    const name = criterion.competency?.trim() || 'Sin competencia';
    const group = groups.get(name) ?? { weight: 0, weighted: 0, scoredWeight: 0 };
    const weight = Number(criterion.weight) || 0;
    group.weight += weight;
    const raw = scores[String(criterion.criterionId)];
    const score = raw == null || raw === '' ? Number.NaN : Number(raw);
    if (Number.isFinite(score)) {
      group.weighted += score * weight;
      group.scoredWeight += weight;
    }
    groups.set(name, group);
  }
  return [...groups.entries()].map(([competency, group]) => ({
    competency,
    weight: Math.round(group.weight * 100) / 100,
    average: group.scoredWeight > 0
      ? Math.round((group.weighted / group.scoredWeight) * 100) / 100
      : null,
  }));
};

const matchesStudentQuery = (name: string | undefined, code: string | undefined, query: string): boolean => {
  const term = normalizeText(query.trim());
  if (!term) return true;
  return normalizeText(`${name ?? ''} ${code ?? ''}`).includes(term);
};

export const TeacherSectionPage: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const sectionId = Number(id);
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const toast = useToast();
  const { confirm } = useConfirm();

  const [section, setSection] = useState<TeacherSectionDetailDto | null>(null);
  const [evaluations, setEvaluations] = useState<EvaluationDto[]>([]);
  const [selectedEvaluationId, setSelectedEvaluationId] = useState(0);
  const [grades, setGrades] = useState<GradeDto[]>([]);
  const [attendance, setAttendance] = useState<AttendanceDto[]>([]);
  const [attendanceDate, setAttendanceDate] = useState(localTodayISO);
  const [acta, setActa] = useState<ActaDto | null>(null);
  const [preview, setPreview] = useState<ActaPreviewDto | null>(null);
  const [studentQuery, setStudentQuery] = useState('');
  const [directoryQuery, setDirectoryQuery] = useState('');
  const [selectedStudent, setSelectedStudent] = useState<DirectoryRow | null>(null);
  const [attendanceHistory, setAttendanceHistory] = useState<AttendanceDto[]>([]);
  const [justifications, setJustifications] = useState<TeacherJustificationDto[]>([]);
  const [resolvingJustification, setResolvingJustification] = useState<TeacherJustificationDto | null>(null);
  const [resolutionStatus, setResolutionStatus] = useState<'APROBADA' | 'RECHAZADA'>('APROBADA');
  const [resolutionResponse, setResolutionResponse] = useState('');
  const [resolutionError, setResolutionError] = useState<string | null>(null);
  const [resolutionSaving, setResolutionSaving] = useState(false);
  const [announcements, setAnnouncements] = useState<PortalAnnouncementDto[]>([]);
  const [announcementModalOpen, setAnnouncementModalOpen] = useState(false);
  const [editingAnnouncement, setEditingAnnouncement] = useState<PortalAnnouncementDto | null>(null);
  const [announcementForm, setAnnouncementForm] = useState({
    title: '',
    message: '',
    type: 'INFO',
  });
  const [announcementError, setAnnouncementError] = useState<string | null>(null);
  const [announcementSaving, setAnnouncementSaving] = useState(false);
  const [deletingAnnouncementId, setDeletingAnnouncementId] = useState<number | null>(null);
  const [materials, setMaterials] = useState<PortalMaterialDto[]>([]);
  const [tasks, setTasks] = useState<PortalTaskDto[]>([]);
  const [teacherEvaluations, setTeacherEvaluations] = useState<TeacherEvaluationDto[]>([]);
  const [materialModalOpen, setMaterialModalOpen] = useState(false);
  const [editingMaterial, setEditingMaterial] = useState<PortalMaterialDto | null>(null);
  const [materialForm, setMaterialForm] = useState({ title: '', description: '', link: '' });
  const [materialFile, setMaterialFile] = useState<File | null>(null);
  const [materialError, setMaterialError] = useState<string | null>(null);
  const [materialSaving, setMaterialSaving] = useState(false);
  const [taskModalOpen, setTaskModalOpen] = useState(false);
  const [editingTask, setEditingTask] = useState<PortalTaskDto | null>(null);
  const [taskForm, setTaskForm] = useState(() => ({
    title: '',
    instructions: '',
    dueDate: localTodayISO(),
    maxScore: '20',
  }));
  const [taskError, setTaskError] = useState<string | null>(null);
  const [taskSaving, setTaskSaving] = useState(false);
  const [deletingMaterialId, setDeletingMaterialId] = useState<number | null>(null);
  const [deletingTaskId, setDeletingTaskId] = useState<number | null>(null);
  const [submissionsTask, setSubmissionsTask] = useState<PortalTaskDto | null>(null);
  const [submissions, setSubmissions] = useState<PortalSubmissionDto[]>([]);
  const [submissionsLoading, setSubmissionsLoading] = useState(false);
  const [gradingSubmission, setGradingSubmission] = useState<PortalSubmissionDto | null>(null);
  const [gradeForm, setGradeForm] = useState({ score: '', feedback: '' });
  const [gradeError, setGradeError] = useState<string | null>(null);
  const [publishingEvaluation, setPublishingEvaluation] = useState(false);
  const [teacherRequests, setTeacherRequests] = useState<TeacherRequestDto[]>([]);
  const [requestsLoading, setRequestsLoading] = useState(false);
  const [gradeChangeTarget, setGradeChangeTarget] = useState<GradeDto | null>(null);
  const [gradeChangeScore, setGradeChangeScore] = useState('');
  const [gradeChangeReason, setGradeChangeReason] = useState('');
  const [gradeChangeError, setGradeChangeError] = useState<string | null>(null);
  const [gradeChangeSaving, setGradeChangeSaving] = useState(false);
  const [actRequestOpen, setActRequestOpen] = useState(false);
  const [actRequestReason, setActRequestReason] = useState('');
  const [actRequestError, setActRequestError] = useState<string | null>(null);
  const [actRequestSaving, setActRequestSaving] = useState(false);
  const [actClosureOpen, setActClosureOpen] = useState(false);
  const [actClosureReason, setActClosureReason] = useState('');
  const [actClosureError, setActClosureError] = useState<string | null>(null);
  const [actClosureSaving, setActClosureSaving] = useState(false);
  const [gradeReviews, setGradeReviews] = useState<TeacherRequestDto[]>([]);
  const [gradeReviewsLoading, setGradeReviewsLoading] = useState(false);
  const [reviewTarget, setReviewTarget] = useState<TeacherRequestDto | null>(null);
  const [reviewDecision, setReviewDecision] = useState<'approve' | 'reject'>('approve');
  const [reviewScore, setReviewScore] = useState('');
  const [reviewResponse, setReviewResponse] = useState('');
  const [reviewError, setReviewError] = useState<string | null>(null);
  const [reviewSaving, setReviewSaving] = useState(false);
  const [historyOpen, setHistoryOpen] = useState(false);
  const [historyLoading, setHistoryLoading] = useState(false);
  const [historyEntries, setHistoryEntries] = useState<TeacherReportHistoryDto[]>([]);
  const [conversations, setConversations] = useState<ConversationMessageDto[]>([]);
  const [messages, setMessages] = useState<DirectMessageDto[]>([]);
  const [selectedConversationKey, setSelectedConversationKey] = useState<string | null>(null);
  const selectedConversationKeyRef = useRef<string | null>(null);
  selectedConversationKeyRef.current = selectedConversationKey;
  const [conversationsLoading, setConversationsLoading] = useState(false);
  const [messagesLoading, setMessagesLoading] = useState(false);
  const [messageSending, setMessageSending] = useState(false);
  const [messageAttachmentSending, setMessageAttachmentSending] = useState(false);
  const [messageBroadcasting, setMessageBroadcasting] = useState(false);
  const [pendingMessageStudentId, setPendingMessageStudentId] = useState<number | null>(null);  const [gradeSaving, setGradeSaving] = useState(false);
  const [importModalOpen, setImportModalOpen] = useState(false);
  const [importText, setImportText] = useState('');
  const [importErrors, setImportErrors] = useState<string[]>([]);
  const [importSummary, setImportSummary] = useState<string | null>(null);
  const [importPreview, setImportPreview] = useState<GradesImportPreviewRow[]>([]);
  const [importSaving, setImportSaving] = useState(false);
  const [importSnapshot, setImportSnapshot] = useState<GradeDto[] | null>(null);
  const [undoingImport, setUndoingImport] = useState(false);
  const [gradesDirty, setGradesDirty] = useState(false);
  const [attendanceDirty, setAttendanceDirty] = useState(false);
  const [gradesAutoSaving, setGradesAutoSaving] = useState(false);
  const [attendanceAutoSaving, setAttendanceAutoSaving] = useState(false);
  const [gradesSavedAt, setGradesSavedAt] = useState<string | null>(null);
  const [attendanceSavedAt, setAttendanceSavedAt] = useState<string | null>(null);
  const [gradebook, setGradebook] = useState<GradebookDto | null>(null);
  const [gradebookLoading, setGradebookLoading] = useState(false);
  const [gradebookSaving, setGradebookSaving] = useState(false);
  const [gradebookDirty, setGradebookDirty] = useState(false);
  const [gradebookSavedAt, setGradebookSavedAt] = useState<string | null>(null);
  const [gradebookQuery, setGradebookQuery] = useState('');
  const [gradebookChanges, setGradebookChanges] = useState<Record<string, GradebookChangeDto>>({});
  const [paletteOpen, setPaletteOpen] = useState(false);
  const [deletingEvaluation, setDeletingEvaluation] = useState(false);
  const [evaluationModalOpen, setEvaluationModalOpen] = useState(false);
  const [editingEvaluationId, setEditingEvaluationId] = useState<number | null>(null);
  const [evaluationForm, setEvaluationForm] = useState(() => ({
    name: '',
    type: 'PRACTICA',
    weight: '100',
    date: localTodayISO(),
    maxScore: '20',
  }));
  const [evaluationError, setEvaluationError] = useState<string | null>(null);
  const [evaluationSaving, setEvaluationSaving] = useState(false);
  const [rubric, setRubric] = useState<RubricEvaluationDto | null>(null);
  const [rubricLoading, setRubricLoading] = useState(false);
  const [rubricModalOpen, setRubricModalOpen] = useState(false);
  const [rubricForm, setRubricForm] = useState<RubricFormRow[]>([]);
  const [rubricError, setRubricError] = useState<string | null>(null);
  const [rubricSaving, setRubricSaving] = useState(false);
  const [studentRubricTarget, setStudentRubricTarget] = useState<GradeDto | null>(null);
  const [studentRubric, setStudentRubric] = useState<RubricNoteDto | null>(null);
  const [studentRubricScores, setStudentRubricScores] = useState<Record<string, string>>({});
  const [studentRubricObservation, setStudentRubricObservation] = useState('');
  const [studentRubricLoading, setStudentRubricLoading] = useState(false);
  const [studentRubricSaving, setStudentRubricSaving] = useState(false);
  const [studentRubricError, setStudentRubricError] = useState<string | null>(null);
  const initialTab = searchParams.get('tab');
  const [tab, setTab] = useState<TabKey>(
    initialTab === 'attendance' || initialTab === 'gradebook' || initialTab === 'students' || initialTab === 'messages' || initialTab === 'act' || initialTab === 'announcements' || initialTab === 'coursework' || initialTab === 'feedback'
      ? initialTab
      : 'grades'
  );
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [exportingActa, setExportingActa] = useState(false);
  const [exportingReport, setExportingReport] = useState(false);
  const [exportingGradebookXlsx, setExportingGradebookXlsx] = useState(false);

  const changeTab = async (next: TabKey): Promise<boolean> => {
    if (tab === 'gradebook' && next !== 'gradebook' && gradebookDirty) {
      const ok = await confirm({
        title: 'Salir del libro de notas',
        message: 'Hay notas del libro sin guardar. Si cambias de pestaña, se perderán los cambios.',
        confirmLabel: 'Salir',
        variant: 'danger',
      });
      if (!ok) return false;
      setGradebookChanges({});
      setGradebookDirty(false);
    }
    setTab(next);
    const params = new URLSearchParams(searchParams);
    params.set('tab', next);
    setSearchParams(params, { replace: true });
    return true;
  };

  const handleTabKeyDown = async (event: React.KeyboardEvent<HTMLDivElement>) => {
    const index = SECTION_TAB_KEYS.indexOf(tab);
    let nextIndex = index;
    if (event.key === 'ArrowRight') nextIndex = (index + 1) % SECTION_TAB_KEYS.length;
    else if (event.key === 'ArrowLeft') nextIndex = (index - 1 + SECTION_TAB_KEYS.length) % SECTION_TAB_KEYS.length;
    else if (event.key === 'Home') nextIndex = 0;
    else if (event.key === 'End') nextIndex = SECTION_TAB_KEYS.length - 1;
    else return;
    event.preventDefault();
    const target = SECTION_TAB_KEYS[nextIndex];
    const navigated = await changeTab(target);
    if (navigated) {
      requestAnimationFrame(() => document.getElementById(`section-tab-${target}`)?.focus());
    }
  };

  useEffect(() => {
    const element = document.getElementById(`section-tab-${tab}`);
    const container = element?.parentElement;
    if (!element || !container) return;
    const rect = element.getBoundingClientRect();
    const containerRect = container.getBoundingClientRect();
    if (rect.left < containerRect.left || rect.right > containerRect.right) {
      element.scrollIntoView({ inline: 'center', block: 'nearest', behavior: 'smooth' });
    }
  }, [tab]);

  useEffect(() => {
    const next = searchParams.get('tab');
    if (next === 'grades' || next === 'gradebook' || next === 'attendance' || next === 'students' || next === 'messages' || next === 'act' || next === 'announcements' || next === 'coursework' || next === 'feedback') {
      setTab(next);
    }
  }, [searchParams]);

  const load = useCallback(async () => {
    if (!sectionId || Number.isNaN(sectionId)) {
      setLoading(false);
      navigate('/my-sections', { replace: true });
      return;
    }
    setLoading(true);
    try {
      const [sectionRes, evaluationRes, attendanceRes, actRes, previewRes, historyRes, justificationRes, announcementRes, materialRes, taskRes, feedbackRes] = await Promise.all([
        portalService.getTeacherSection(sectionId),
        portalService.getTeacherEvaluations(sectionId),
        portalService.getTeacherAttendance(sectionId, attendanceDate),
        portalService.getTeacherActa(sectionId),
        portalService.getTeacherActaPreview(sectionId),
        portalService.getTeacherAttendanceHistory(sectionId),
        portalService.getTeacherJustifications(sectionId),
        portalService.getTeacherAnnouncements(sectionId),
        portalService.getTeacherMaterials(sectionId),
        portalService.getTeacherTasks(sectionId),
        portalService.getTeacherSectionEvaluations(sectionId),
      ]);
      setSection(sectionRes.data);
      setEvaluations(evaluationRes.data);
      setSelectedEvaluationId((current) =>
        evaluationRes.data.some((evaluation) => evaluation.id === current)
          ? current
          : evaluationRes.data[0]?.id ?? 0
      );
      setAttendance(attendanceRes.data);
      setActa(actRes.data);
      setPreview(previewRes.data);
      setAttendanceHistory(historyRes.data);
      setJustifications(justificationRes.data);
      setAnnouncements(announcementRes.data);
      setMaterials(materialRes.data);
      setTasks(taskRes.data);
      setTeacherEvaluations(feedbackRes.data);
      setAttendanceDirty(false);
    } catch {
      toast.error('No se pudo cargar la sección o no tienes acceso');
      navigate('/my-sections', { replace: true });
    } finally {
      setLoading(false);
    }
  }, [sectionId, attendanceDate, toast, navigate]);

  useEffect(() => {
    load();
  }, [load]);

  const loadPreview = useCallback(async () => {
    if (!sectionId) return;
    try {
      const response = await portalService.getTeacherActaPreview(sectionId);
      setPreview(response.data);
    } catch {
      // La vista previa es complementaria; no bloquea la gestión de la sección.
    }
  }, [sectionId]);

  const loadJustifications = useCallback(async () => {
    if (!sectionId) return;
    try {
      const response = await portalService.getTeacherJustifications(sectionId);
      setJustifications(response.data);
    } catch {
      // El listado de justificaciones no debe bloquear la gestión de asistencia.
    }
  }, [sectionId]);

  useEffect(() => {
    if (!sectionId) return;
    setRequestsLoading(true);
    setGradeReviewsLoading(true);
    Promise.all([
      approvalService.getSectionRequests(sectionId),
      approvalService.getSectionGradeReviews(sectionId),
    ])
      .then(([requestResponse, reviewResponse]) => {
        setTeacherRequests(requestResponse.data);
        setGradeReviews(reviewResponse.data);
      })
      .catch(() => undefined)
      .finally(() => {
        setRequestsLoading(false);
        setGradeReviewsLoading(false);
      });
  }, [sectionId]);

  const loadConversation = useCallback(async (studentId: number) => {    setMessagesLoading(true);
    try {
      const response = await messagingService.getTeacherConversation(sectionId, studentId);
      setMessages(response.data);
      setConversations((items) => items.map((item) => (
        item.studentId === studentId ? { ...item, unreadCount: 0 } : item
      )));
    } catch {
      toast.error('No se pudo cargar la conversación.');
    } finally {
      setMessagesLoading(false);
    }
  }, [sectionId, toast]);

  useEffect(() => {
    if (tab !== 'messages') return;
    setConversationsLoading(true);
    messagingService.getTeacherConversations(sectionId)
      .then((response) => setConversations(response.data))
      .catch(() => toast.error('No se pudieron cargar las conversaciones.'))
      .finally(() => setConversationsLoading(false));
  }, [tab, sectionId, toast]);

  useEffect(() => {
    if (tab !== 'messages') return;
    const timer = window.setInterval(() => {
      messagingService.getTeacherConversations(sectionId)
        .then((response) => setConversations(response.data))
        .catch(() => undefined);
    }, 15_000);
    return () => window.clearInterval(timer);
  }, [tab, sectionId]);

  useEffect(() => {
    if (tab !== 'messages') return;
    const controller = new AbortController();
    let retryTimer: number | undefined;
    let stopped = false;

    const connect = async () => {
      try {
        await messagingService.streamMessages((message) => {
          if (message.sectionId !== sectionId) return;
          const key = `${message.sectionId}-${message.teacherId}-${message.studentId}`;
          const current = selectedConversationKeyRef.current;
          if (key === current) {
            setMessages((items) => (
              items.some((item) => item.id === message.id) ? items : [...items, message]
            ));
          } else {
            toast.success(`Nuevo mensaje de ${message.studentName || 'un estudiante'}.`);
          }
          messagingService.getTeacherConversations(sectionId)
            .then((response) => setConversations(response.data))
            .catch(() => undefined);
        }, (receipt) => {
          if (receipt.sectionId !== sectionId) return;
          const key = `${receipt.sectionId}-${receipt.teacherId}-${receipt.studentId}`;
          if (key !== selectedConversationKeyRef.current) return;
          setMessages((items) => items.map((item) => (
            item.senderRole === 'DOCENTE'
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
  }, [tab, sectionId, toast]);

  useEffect(() => {
    if (tab !== 'messages' || !selectedConversationKey) return;
    const conversation = conversations.find((item) => (
      `${item.sectionId}-${item.teacherId}-${item.studentId}` === selectedConversationKey
    ));
    if (!conversation) return;
    const timer = window.setInterval(() => {
      messagingService.getTeacherConversation(sectionId, conversation.studentId)
        .then((response) => setMessages(response.data))
        .catch(() => undefined);
    }, 4_000);
    return () => window.clearInterval(timer);
  }, [tab, sectionId, selectedConversationKey, conversations]);

  useEffect(() => {
    if (tab !== 'messages' || selectedConversationKey || conversations.length === 0) return;
    const first = pendingMessageStudentId
      ? conversations.find((item) => item.studentId === pendingMessageStudentId) ?? conversations[0]
      : conversations[0];
    const key = `${first.sectionId}-${first.teacherId}-${first.studentId}`;
    setSelectedConversationKey(key);
    setPendingMessageStudentId(null);
    void loadConversation(first.studentId);
  }, [tab, conversations, selectedConversationKey, loadConversation, pendingMessageStudentId]);

  const selectConversation = (conversation: ConversationMessageDto) => {
    const key = `${conversation.sectionId}-${conversation.teacherId}-${conversation.studentId}`;
    setSelectedConversationKey(key);
    void loadConversation(conversation.studentId);
  };

  const openMessagesForStudent = (studentId: number) => {
    const conversation = conversations.find((item) => item.studentId === studentId);
    setSelectedStudent(null);
    if (conversation) {
      selectConversation(conversation);
    } else {
      setSelectedConversationKey(null);
      setPendingMessageStudentId(studentId);
    }
    changeTab('messages');
  };

  const sendMessage = async (content: string): Promise<boolean> => {
    if (!selectedConversationKey) return false;
    const conversation = conversations.find((item) => (
      `${item.sectionId}-${item.teacherId}-${item.studentId}` === selectedConversationKey
    ));
    if (!conversation) return false;
    setMessageSending(true);
    try {
      const response = await messagingService.sendTeacherMessage(sectionId, conversation.studentId, content);
      setMessages((items) => [...items, response.data]);
      setConversations((items) => items.map((item) => (
        item.studentId === conversation.studentId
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

  const sendMessageAttachment = async (file: File, content: string): Promise<boolean> => {
    if (!selectedConversationKey) return false;
    const conversation = conversations.find((item) => (
      `${item.sectionId}-${item.teacherId}-${item.studentId}` === selectedConversationKey
    ));
    if (!conversation) return false;
    setMessageAttachmentSending(true);
    try {
      const response = await messagingService.sendTeacherAttachment(
        sectionId, conversation.studentId, content, file
      );
      setMessages((items) => [...items, response.data]);
      setConversations((items) => items.map((item) => (
        item.studentId === conversation.studentId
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

  const broadcastMessage = async (content: string, file?: File | null): Promise<boolean> => {
    if (!content.trim() && !file) return false;
    setMessageBroadcasting(true);
    try {
      const response = await messagingService.broadcastTeacherMessage(sectionId, content, file);
      toast.success(`Mensaje enviado a ${response.data} ${response.data === 1 ? 'estudiante' : 'estudiantes'}.`);
      const refreshed = await messagingService.getTeacherConversations(sectionId);
      setConversations(refreshed.data);
      if (selectedConversationKey) {
        const conversation = refreshed.data.find((item) => (
          `${item.sectionId}-${item.teacherId}-${item.studentId}` === selectedConversationKey
        ));
        if (conversation) {
          const messagesResponse = await messagingService.getTeacherConversation(
            sectionId, conversation.studentId
          );
          setMessages(messagesResponse.data);
        }
      }
      return true;
    } catch (err) {
      toast.error(getApiErrorMessage(err, 'No se pudo enviar el mensaje grupal.'));
      return false;
    } finally {
      setMessageBroadcasting(false);
    }
  };

  const downloadMessageAttachment = async (message: DirectMessageDto) => {
    try {
      await fileService.downloadAttachment(
        'messages', message.id, message.attachmentName ?? 'adjunto'
      );
    } catch {
      toast.error('No se pudo descargar el adjunto.');
    }
  };

  const openAnnouncementModal = (announcement?: PortalAnnouncementDto) => {
    setEditingAnnouncement(announcement ?? null);
    setAnnouncementForm(announcement
      ? { title: announcement.title, message: announcement.message, type: announcement.type }
      : { title: '', message: '', type: 'INFO' });
    setAnnouncementError(null);
    setAnnouncementModalOpen(true);
  };

  const saveAnnouncement = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setAnnouncementError(null);
    const title = announcementForm.title.trim();
    const message = announcementForm.message.trim();
    if (!title) {
      setAnnouncementError('El título del comunicado es obligatorio.');
      return;
    }
    if (!message) {
      setAnnouncementError('El mensaje del comunicado es obligatorio.');
      return;
    }

    setAnnouncementSaving(true);
    try {
      const payload = {
        title,
        message,
        type: announcementForm.type,
      };
      if (editingAnnouncement) {
        const response = await portalService.updateTeacherAnnouncement(editingAnnouncement.id, payload);
        setAnnouncements((items) => items.map((item) => item.id === editingAnnouncement.id ? response.data : item));
        toast.success('Comunicado actualizado correctamente.');
      } else {
        const response = await portalService.createTeacherAnnouncement(sectionId, payload);
        setAnnouncements((items) => [response.data, ...items]);
        toast.success('Comunicado publicado correctamente.');
      }
      setAnnouncementModalOpen(false);
      setEditingAnnouncement(null);
    } catch (err) {
      setAnnouncementError(getApiErrorMessage(err, editingAnnouncement
        ? 'No se pudo actualizar el comunicado.'
        : 'No se pudo publicar el comunicado.'));
    } finally {
      setAnnouncementSaving(false);
    }
  };

  const deleteAnnouncement = async (announcement: PortalAnnouncementDto) => {
    const ok = await confirm({
      title: 'Retirar comunicado',
      message: `El comunicado "${announcement.title}" dejará de ser visible para los estudiantes.`,
      confirmLabel: 'Retirar',
      variant: 'danger',
    });
    if (!ok) return;

    setDeletingAnnouncementId(announcement.id);
    try {
      await portalService.deleteTeacherAnnouncement(announcement.id);
      setAnnouncements((items) => items.filter((item) => item.id !== announcement.id));
      toast.success('Comunicado retirado.');
    } catch {
      toast.error('No se pudo retirar el comunicado.');
    } finally {
      setDeletingAnnouncementId(null);
    }
  };

  const openMaterialModal = (material?: PortalMaterialDto) => {
    setEditingMaterial(material ?? null);
    setMaterialForm(material
      ? {
        title: material.title,
        description: material.description ?? '',
        link: material.link ?? '',
      }
      : { title: '', description: '', link: '' });
    setMaterialFile(null);
    setMaterialError(null);
    setMaterialModalOpen(true);
  };

  const saveMaterial = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setMaterialError(null);
    const title = materialForm.title.trim();
    if (!title) {
      setMaterialError('El título del material es obligatorio.');
      return;
    }

    setMaterialSaving(true);
    try {
      const payload = {
        title,
        description: materialForm.description.trim() || undefined,
        link: materialForm.link.trim() || undefined,
      };
      if (editingMaterial) {
        const response = await portalService.updateTeacherMaterial(editingMaterial.id, payload);
        setMaterials((items) => items.map((item) => item.id === editingMaterial.id ? response.data : item));
        toast.success('Material actualizado correctamente.');
      } else {
        const response = await portalService.createTeacherMaterial(sectionId, payload, materialFile);
        setMaterials((items) => [response.data, ...items]);
        toast.success('Material publicado correctamente.');
      }
      setMaterialModalOpen(false);
      setEditingMaterial(null);
    } catch (err) {
      setMaterialError(getApiErrorMessage(err, editingMaterial
        ? 'No se pudo actualizar el material.'
        : 'No se pudo publicar el material.'));
    } finally {
      setMaterialSaving(false);
    }
  };

  const deleteMaterial = async (material: PortalMaterialDto) => {
    const ok = await confirm({
      title: 'Retirar material',
      message: `El material "${material.title}" dejará de ser visible para los estudiantes.`,
      confirmLabel: 'Retirar',
      variant: 'danger',
    });
    if (!ok) return;

    setDeletingMaterialId(material.id);
    try {
      await portalService.deleteTeacherMaterial(material.id);
      setMaterials((items) => items.filter((item) => item.id !== material.id));
      toast.success('Material retirado.');
    } catch {
      toast.error('No se pudo retirar el material.');
    } finally {
      setDeletingMaterialId(null);
    }
  };

  const openTaskModal = (task?: PortalTaskDto) => {
    setEditingTask(task ?? null);
    setTaskForm(task
      ? {
        title: task.title,
        instructions: task.instructions,
        dueDate: task.dueDate.slice(0, 10),
        maxScore: String(task.maxScore),
      }
      : { title: '', instructions: '', dueDate: localTodayISO(), maxScore: '20' });
    setTaskError(null);
    setTaskModalOpen(true);
  };

  const saveTask = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setTaskError(null);
    const title = taskForm.title.trim();
    const instructions = taskForm.instructions.trim();
    const maxScore = Number(taskForm.maxScore);
    if (!title) {
      setTaskError('El título de la tarea es obligatorio.');
      return;
    }
    if (!instructions) {
      setTaskError('Las instrucciones de la tarea son obligatorias.');
      return;
    }
    if (!taskForm.dueDate) {
      setTaskError('La fecha límite es obligatoria.');
      return;
    }
    if (!Number.isFinite(maxScore) || maxScore <= 0 || maxScore > 20) {
      setTaskError('El puntaje máximo debe estar entre 0.01 y 20.');
      return;
    }

    setTaskSaving(true);
    try {
      const payload = {
        title,
        instructions,
        dueDate: taskForm.dueDate,
        maxScore,
      };
      if (editingTask) {
        const response = await portalService.updateTeacherTask(editingTask.id, payload);
        setTasks((items) => items
          .map((item) => item.id === editingTask.id ? response.data : item)
          .sort((a, b) => a.dueDate.localeCompare(b.dueDate)));
        toast.success('Tarea actualizada correctamente.');
      } else {
        const response = await portalService.createTeacherTask(sectionId, payload);
        setTasks((items) => [...items, response.data].sort((a, b) => a.dueDate.localeCompare(b.dueDate)));
        toast.success('Tarea publicada correctamente.');
      }
      setTaskModalOpen(false);
      setEditingTask(null);
    } catch (err) {
      setTaskError(getApiErrorMessage(err, editingTask
        ? 'No se pudo actualizar la tarea.'
        : 'No se pudo publicar la tarea.'));
    } finally {
      setTaskSaving(false);
    }
  };

  const deleteTask = async (task: PortalTaskDto) => {
    const ok = await confirm({
      title: 'Retirar tarea',
      message: `La tarea "${task.title}" dejará de ser visible para los estudiantes.`,
      confirmLabel: 'Retirar',
      variant: 'danger',
    });
    if (!ok) return;

    setDeletingTaskId(task.id);
    try {
      await portalService.deleteTeacherTask(task.id);
      setTasks((items) => items.filter((item) => item.id !== task.id));
      toast.success('Tarea retirada.');
    } catch {
      toast.error('No se pudo retirar la tarea.');
    } finally {
      setDeletingTaskId(null);
    }
  };

  const openSubmissions = async (task: PortalTaskDto) => {
    setSubmissionsTask(task);
    setSubmissions([]);
    setSubmissionsLoading(true);
    try {
      const response = await portalService.getTeacherTaskSubmissions(task.id);
      setSubmissions(response.data);
    } catch {
      toast.error('No se pudieron cargar las entregas.');
    } finally {
      setSubmissionsLoading(false);
    }
  };

  const openGrade = (submission: PortalSubmissionDto) => {
    setGradingSubmission(submission);
    setGradeForm({
      score: submission.score != null ? String(submission.score) : '',
      feedback: submission.feedback ?? '',
    });
    setGradeError(null);
  };

  const saveGrade = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!gradingSubmission) return;
    const score = Number(gradeForm.score);
    const maxScore = gradingSubmission.taskMaxScore ?? 20;
    if (!Number.isFinite(score) || score < 0 || score > maxScore) {
      setGradeError(`La nota debe estar entre 0 y ${maxScore}.`);
      return;
    }

    setGradeSaving(true);
    try {
      const response = await portalService.gradeTeacherSubmission(gradingSubmission.id, {
        score,
        feedback: gradeForm.feedback.trim() || undefined,
      });
      setSubmissions((items) => items.map((item) =>
        item.id === response.data.id ? response.data : item
      ));
      setGradingSubmission(null);
      toast.success('Entrega calificada correctamente.');
    } catch (err) {
      setGradeError(getApiErrorMessage(err, 'No se pudo calificar la entrega.'));
    } finally {
      setGradeSaving(false);
    }
  };

  const loadGrades = useCallback(async () => {
    if (!selectedEvaluationId) {
      setGrades([]);
      return;
    }
    try {
      const response = await portalService.getTeacherGrades(selectedEvaluationId);
      setGrades(response.data);
      setGradesDirty(false);
    } catch {
      toast.error('No se pudieron cargar las notas');
    }
  }, [selectedEvaluationId, toast]);

  useEffect(() => {
    loadGrades();
  }, [loadGrades]);

  const loadRubric = useCallback(async () => {
    if (!selectedEvaluationId) {
      setRubric(null);
      return;
    }
    setRubricLoading(true);
    try {
      const response = await rubricService.getTeacherRubric(selectedEvaluationId);
      setRubric(response.data);
    } catch {
      setRubric(null);
    } finally {
      setRubricLoading(false);
    }
  }, [selectedEvaluationId]);

  useEffect(() => {
    void loadRubric();
  }, [loadRubric]);

  useEffect(() => {
    setImportSnapshot(null);
  }, [selectedEvaluationId]);

  useEffect(() => {
    if (tab !== 'gradebook') return;
    let active = true;
    setGradebookLoading(true);
    portalService.getTeacherGradebook(sectionId)
      .then((response) => {
        if (!active) return;
        setGradebook(response.data);
        setGradebookChanges({});
        setGradebookDirty(false);
      })
      .catch(() => {
        if (active) toast.error('No se pudo cargar el libro de notas.');
      })
      .finally(() => {
        if (active) setGradebookLoading(false);
      });
    return () => {
      active = false;
    };
  }, [tab, sectionId, toast]);

  useEffect(() => {
    const handleBeforeUnload = (event: BeforeUnloadEvent) => {
      if (!gradesDirty && !attendanceDirty && !gradebookDirty) return;
      event.preventDefault();
      event.returnValue = '';
    };
    window.addEventListener('beforeunload', handleBeforeUnload);
    return () => window.removeEventListener('beforeunload', handleBeforeUnload);
  }, [gradesDirty, attendanceDirty, gradebookDirty]);

  const selectedEvaluation = evaluations.find((evaluation) => evaluation.id === selectedEvaluationId);
  const closed = acta?.status === 'CERRADA';
  const hasUnsavedChanges = gradesDirty || attendanceDirty || gradebookDirty;

  const leaveSection = async () => {
    if (hasUnsavedChanges) {
      const ok = await confirm({
        title: 'Cambios sin guardar',
        message: 'Tienes notas, asistencia o libreta sin guardar. Si sales ahora perderás esos cambios.',
        confirmLabel: 'Salir sin guardar',
        variant: 'danger',
      });
      if (!ok) return;
    }
    navigate('/my-sections');
  };
  const attendanceTotals = useMemo(() => attendanceSummary(attendance), [attendance]);
  const attendanceHistoryTotals = useMemo(
    () => attendanceHistorySummary(attendanceHistory),
    [attendanceHistory]
  );
  const gradeTotals = useMemo(() => gradesSummary(grades), [grades]);
  const totalWeight = useMemo(() => evaluationWeight(evaluations), [evaluations]);
  const rubricFormTotal = useMemo(
    () => rubricForm.reduce((sum, row) => {
      const value = Number(row.weight);
      return sum + (Number.isFinite(value) ? value : 0);
    }, 0),
    [rubricForm]
  );
  const liveStudentFinal = useMemo(
    () => (studentRubric
      ? computeLiveFinalScore(studentRubric.criteria, studentRubricScores, selectedEvaluation?.maxScore ?? 20)
      : null),
    [studentRubric, studentRubricScores, selectedEvaluation]
  );
  const liveStudentCompetencies = useMemo(
    () => (studentRubric ? computeLiveCompetencies(studentRubric.criteria, studentRubricScores) : []),
    [studentRubric, studentRubricScores]
  );
  const pendingClosure = teacherRequests.some(
    (request) => request.type === 'CIERRE_ACTA' && request.status === 'PENDIENTE'
  );
  const incompleteStudents = useMemo(
    () => (preview?.students ?? []).filter(
      (student) => student.gradedCount < evaluations.length
    ),
    [preview, evaluations.length]
  );
  const canCloseActa = !closed
    && evaluations.length > 0
    && totalWeight === 100
    && incompleteStudents.length === 0;
  const pendingJustifications = useMemo(
    () => justifications.filter((justification) => justification.status === 'PENDIENTE'),
    [justifications]
  );
  const resolvedJustifications = useMemo(
    () => justifications.filter((justification) => justification.status !== 'PENDIENTE'),
    [justifications]
  );
  const directoryRows = useMemo<DirectoryRow[]>(() => {
    const minimum = preview?.minimumGrade ?? 12;
    const previewById = new Map((preview?.students ?? []).map((item) => [item.studentId, item]));
    const actaById = new Map((acta?.details ?? []).map((item) => [item.studentId, item]));

    return (section?.students ?? []).map((student) => {
      const previewStudent = previewById.get(student.id);
      const actaStudent = actaById.get(student.id);
      const records = attendanceHistory.filter((record) => record.studentId === student.id);
      const attended = records.filter((record) => record.status !== 'AUSENTE').length;
      const attendanceRate = records.length > 0 ? Math.round((attended / records.length) * 100) : null;
      const studentJustifications = justifications.filter((item) => item.studentId === student.id);
      const average = previewStudent?.average ?? actaStudent?.average ?? null;
      const approved = previewStudent?.approved ?? actaStudent?.approved ?? null;
      const gradedCount = previewStudent?.gradedCount ?? (actaStudent ? evaluations.length : null);

      const status = average == null
        ? { label: 'Sin promedio', variant: 'outline' as const }
        : approved
          ? { label: 'Aprobado', variant: 'success' as const }
          : average < minimum
            ? { label: 'En riesgo', variant: 'danger' as const }
            : { label: 'En curso', variant: 'info' as const };

      return {
        ...student,
        average,
        approved,
        gradedCount,
        attendanceRate,
        attendanceRecords: records.length,
        justificationCount: studentJustifications.length,
        pendingJustificationCount: studentJustifications.filter((item) => item.status === 'PENDIENTE').length,
        status,
      };
    });
  }, [section, preview, acta, attendanceHistory, justifications, evaluations.length]);
  const directoryStats = useMemo(() => {
    const withAttendance = directoryRows.filter((row) => row.attendanceRate != null);
    return {
      approved: directoryRows.filter((row) => row.approved).length,
      atRisk: directoryRows.filter((row) => (
        (row.average != null && !row.approved)
        || (row.attendanceRate != null && row.attendanceRate < 75)
      )).length,
      attendance: withAttendance.length > 0
        ? Math.round(withAttendance.reduce((sum, row) => sum + (row.attendanceRate ?? 0), 0) / withAttendance.length)
        : null,
    };
  }, [directoryRows]);
  const filteredDirectory = useMemo(
    () => directoryRows.filter((row) => matchesStudentQuery(row.name, row.code, directoryQuery)),
    [directoryRows, directoryQuery]
  );

  const gradebookEvaluations = useMemo<GradebookEvaluation[]>(
    () => (gradebook?.evaluations ?? []).map((evaluation) => ({
      id: evaluation.id,
      name: evaluation.name,
      type: evaluation.type,
      weight: evaluation.weight,
      maxScore: evaluation.maxScore,
      published: evaluation.published,
      date: evaluation.date,
    })),
    [gradebook]
  );

  const gradebookRows = useMemo<GradebookRow[]>(
    // El panel aplica el filtro de búsqueda; aquí se envían todas las filas para
    // que el contador "X de Y estudiantes" refleje el total de la sección.
    () => (gradebook?.students ?? [])
      .map((row) => ({
        studentId: row.studentId,
        studentCode: row.studentCode,
        studentName: row.studentName,
        cells: Object.fromEntries(row.grades.map((cell) => [
          String(cell.evaluationId),
          { score: cell.score, observation: cell.observation },
        ])),
        average: row.average,
        approved: row.approved,
        gradedCount: row.gradedCount,
      })),
    [gradebook]
  );

  const unreadMessages = conversations.reduce((sum, item) => sum + item.unreadCount, 0);
  const sectionTabs: { key: TabKey; label: string; icon: React.ReactNode; count?: number }[] = [
    { key: 'grades', label: 'Notas', icon: <Pencil size={15} /> },
    { key: 'gradebook', label: 'Libreta', icon: <Table2 size={15} /> },
    { key: 'attendance', label: 'Asistencia', icon: <UserCheck size={15} /> },
    { key: 'students', label: 'Estudiantes', icon: <Users size={15} /> },
    { key: 'messages', label: 'Mensajes', icon: <MessageSquare size={15} />, count: unreadMessages || undefined },
    { key: 'act', label: 'Acta', icon: <CheckCircle2 size={15} /> },
    { key: 'announcements', label: 'Comunicados', icon: <Megaphone size={15} />, count: announcements.length || undefined },
    { key: 'coursework', label: 'Materiales', icon: <BookOpen size={15} />, count: tasks.length || undefined },
    { key: 'feedback', label: 'Evaluación', icon: <Star size={15} />, count: teacherEvaluations.length || undefined },
  ];

  const paletteItems: CommandPaletteItem[] = [
    ...sectionTabs.map((item) => ({
      id: `tab-${item.key}`,
      label: item.label,
      description: 'Ir a esta pestaña de la sección',
      group: 'Navegación',
      icon: item.icon,
      keywords: `${item.label} ${item.key}`,
    })),
    ...(section?.students ?? []).map((student) => ({
      id: `student-${student.id}`,
      label: student.name,
      description: `${student.code} · ${student.email ?? 'Sin correo'}`,
      group: 'Estudiantes',
      icon: <Users size={16} />,
      keywords: `${student.code} ${student.name}`,
    })),
    ...(gradebookDirty ? [{
      id: 'action-save-gradebook',
      label: 'Guardar libro de notas',
      description: 'Guardar los cambios pendientes del libro',
      group: 'Acciones',
      icon: <Table2 size={16} />,
      keywords: 'guardar libro notas',
    }] : []),
    {
      id: 'action-export-gradebook',
      label: 'Exportar libro de notas en CSV',
      description: 'Descargar la matriz completa para Excel',
      group: 'Acciones',
      icon: <Download size={16} />,
      keywords: 'exportar descargar csv excel libro',
    },
    {
      id: 'action-history',
      label: 'Historial de la sección',
      description: 'Ver cambios de notas y actas',
      group: 'Acciones',
      icon: <History size={16} />,
      keywords: 'historial cambios auditoría',
    },
  ];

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

  const handlePaletteSelect = (item: CommandPaletteItem) => {
    setPaletteOpen(false);
    if (item.id.startsWith('tab-')) {
      void changeTab(item.id.replace('tab-', '') as TabKey);
      return;
    }
    if (item.id.startsWith('student-')) {
      const studentId = Number(item.id.replace('student-', ''));
      const row = directoryRows.find((student) => student.id === studentId);
      if (row) setSelectedStudent(row);
      return;
    }
    if (item.id === 'action-save-gradebook') {
      void saveGradebook();
      return;
    }
    if (item.id === 'action-export-gradebook') {
      exportGradebookCsv();
      return;
    }
    if (item.id === 'action-history') {
      void openHistory();
    }
  };

  useEffect(() => {
    if (!gradesDirty || closed || !selectedEvaluationId || saving) return;
    const timer = window.setTimeout(async () => {
      setGradesAutoSaving(true);
      try {
        await portalService.saveTeacherGrades(selectedEvaluationId, grades);
        setGradesDirty(false);
        setGradesSavedAt(new Date().toLocaleTimeString('es-PE', { hour: '2-digit', minute: '2-digit' }));
        await loadPreview();
      } catch {
        toast.error('No se pudieron autoguardar las notas.');
      } finally {
        setGradesAutoSaving(false);
      }
    }, 1800);
    return () => window.clearTimeout(timer);
  }, [grades, gradesDirty, closed, selectedEvaluationId, saving, loadPreview, toast]);

  useEffect(() => {
    if (!attendanceDirty || closed || saving) return;
    const timer = window.setTimeout(async () => {
      setAttendanceAutoSaving(true);
      try {
        await portalService.saveTeacherAttendance(sectionId, attendanceDate, attendance);
        setAttendanceDirty(false);
        setAttendanceSavedAt(new Date().toLocaleTimeString('es-PE', { hour: '2-digit', minute: '2-digit' }));
        const historyResponse = await portalService.getTeacherAttendanceHistory(sectionId);
        setAttendanceHistory(historyResponse.data);
      } catch {
        toast.error('No se pudo autoguardar la asistencia.');
      } finally {
        setAttendanceAutoSaving(false);
      }
    }, 1800);
    return () => window.clearTimeout(timer);
  }, [attendance, attendanceDirty, closed, saving, sectionId, attendanceDate, toast]);

  const setAllAttendance = (status: string) => {
    setAttendance((items) => items.map((item) => ({ ...item, status })));
    setAttendanceDirty(true);
  };

  const changeEvaluation = async (evaluationId: number) => {
    if (gradesDirty) {
      const ok = await confirm({
        title: 'Cambiar de evaluación',
        message: 'Hay notas sin guardar. Si cambias de evaluación, se perderán los cambios.',
        confirmLabel: 'Cambiar',
        variant: 'danger',
      });
      if (!ok) return;
    }
    setGradesDirty(false);
    setImportSnapshot(null);
    setSelectedEvaluationId(evaluationId);
  };

  const changeAttendanceDate = async (value: string) => {
    if (value === attendanceDate) return;
    if (attendanceDirty) {
      const ok = await confirm({
        title: 'Cambiar de fecha',
        message: 'Hay asistencia sin guardar. Si cambias de fecha, se perderán los cambios.',
        confirmLabel: 'Cambiar',
        variant: 'danger',
      });
      if (!ok) return;
    }
    setAttendanceDirty(false);
    setAttendanceDate(value);
  };

  const openEvaluationModal = (evaluation?: EvaluationDto) => {
    setEvaluationError(null);
    setEditingEvaluationId(evaluation?.id ?? null);
    setEvaluationForm(evaluation ? {
      name: evaluation.name,
      type: evaluation.type || 'PRACTICA',
      weight: String(evaluation.weight ?? 0),
      date: evaluation.date ?? localTodayISO(),
      maxScore: String(evaluation.maxScore ?? 20),
    } : {
      name: '',
      type: 'PRACTICA',
      weight: String(Math.max(0, Math.round((100 - totalWeight) * 100) / 100)),
      date: localTodayISO(),
      maxScore: '20',
    });
    setEvaluationModalOpen(true);
  };

  const saveEvaluation = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setEvaluationError(null);
    const name = evaluationForm.name.trim();
    const weight = Number(evaluationForm.weight);
    const maxScore = Number(evaluationForm.maxScore);

    if (!name) {
      setEvaluationError('El nombre de la evaluación es obligatorio.');
      return;
    }
    if (!Number.isFinite(weight) || weight < 0 || weight > 100) {
      setEvaluationError('El peso debe estar entre 0 y 100.');
      return;
    }
    if (!Number.isFinite(maxScore) || maxScore <= 0 || maxScore > 20) {
      setEvaluationError('La nota máxima debe estar entre 0.01 y 20.');
      return;
    }

    setEvaluationSaving(true);
    try {
      const payload = {
        name,
        type: evaluationForm.type,
        weight,
        date: evaluationForm.date || null,
        maxScore,
      };
      const response = editingEvaluationId
        ? await portalService.updateTeacherEvaluation(editingEvaluationId, payload)
        : await portalService.createTeacherEvaluation(sectionId, payload);
      const evaluationsResponse = await portalService.getTeacherEvaluations(sectionId);
      setEvaluations(evaluationsResponse.data);
      setSelectedEvaluationId(response.data.id ?? evaluationsResponse.data[0]?.id ?? 0);
      await loadPreview();
      setEvaluationModalOpen(false);
      toast.success(editingEvaluationId ? 'Evaluación actualizada.' : 'Evaluación creada.');
    } catch (err) {
      setEvaluationError(getApiErrorMessage(err, 'No se pudo guardar la evaluación.'));
    } finally {
      setEvaluationSaving(false);
    }
  };

  const openRubricModal = () => {
    setRubricError(null);
    const rows = (rubric?.criteria ?? []).map((criterion) => ({
      key: nextRubricRowKey(),
      name: criterion.name,
      description: criterion.description ?? '',
      competency: criterion.competency ?? '',
      weight: String(criterion.weight ?? 0),
    }));
    setRubricForm(rows.length > 0
      ? rows
      : [{ key: nextRubricRowKey(), name: '', description: '', competency: '', weight: '100' }]);
    setRubricModalOpen(true);
  };

  const updateRubricRow = (key: string, patch: Partial<RubricFormRow>) => {
    setRubricForm((items) => items.map((item) => (item.key === key ? { ...item, ...patch } : item)));
  };

  const addRubricRow = () => {
    setRubricForm((items) => [
      ...items,
      { key: nextRubricRowKey(), name: '', description: '', competency: '', weight: '' },
    ]);
  };

  const removeRubricRow = (key: string) => {
    setRubricForm((items) => items.filter((item) => item.key !== key));
  };

  const saveRubricDefinition = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!selectedEvaluation?.id) return;
    setRubricError(null);
    if (rubricForm.length === 0) {
      setRubricError('Agrega al menos un criterio a la rúbrica.');
      return;
    }
    const criteria = [];
    for (const [index, row] of rubricForm.entries()) {
      const name = row.name.trim();
      const weight = Number(row.weight);
      if (!name) {
        setRubricError(`El nombre del criterio ${index + 1} es obligatorio.`);
        return;
      }
      if (!Number.isFinite(weight) || weight < 0 || weight > 100) {
        setRubricError(`El peso del criterio "${name}" debe estar entre 0 y 100.`);
        return;
      }
      criteria.push({
        name,
        description: row.description.trim() || undefined,
        competency: row.competency.trim() || undefined,
        weight,
        order: index + 1,
      });
    }
    if (Math.abs(rubricFormTotal - 100) > 0.001) {
      setRubricError(`La suma de los pesos debe ser 100. Actual: ${Math.round(rubricFormTotal * 100) / 100}%.`);
      return;
    }

    setRubricSaving(true);
    try {
      const response = await rubricService.saveTeacherRubric(selectedEvaluation.id, { criteria });
      setRubric(response.data);
      setRubricModalOpen(false);
      toast.success('Rúbrica guardada correctamente.');
      await loadPreview();
    } catch (err) {
      setRubricError(getApiErrorMessage(err, 'No se pudo guardar la rúbrica.'));
    } finally {
      setRubricSaving(false);
    }
  };

  const openStudentRubric = async (grade: GradeDto) => {
    if (!selectedEvaluation?.id) return;
    setStudentRubricTarget(grade);
    setStudentRubric(null);
    setStudentRubricScores({});
    setStudentRubricObservation('');
    setStudentRubricError(null);
    setStudentRubricLoading(true);
    try {
      const response = await rubricService.getTeacherStudentRubric(selectedEvaluation.id, grade.studentId);
      const scores: Record<string, string> = {};
      response.data.criteria.forEach((criterion) => {
        scores[String(criterion.criterionId)] = criterion.score == null ? '' : String(criterion.score);
      });
      setStudentRubric(response.data);
      setStudentRubricScores(scores);
      setStudentRubricObservation(response.data.observation ?? '');
    } catch (err) {
      setStudentRubricError(getApiErrorMessage(err, 'No se pudo cargar la rúbrica del estudiante.'));
    } finally {
      setStudentRubricLoading(false);
    }
  };

  const saveStudentRubricNote = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!selectedEvaluation?.id || !studentRubricTarget) return;
    setStudentRubricError(null);
    if (!studentRubric || studentRubric.criteria.length === 0) {
      setStudentRubricError('Primero configura los criterios de la rúbrica.');
      return;
    }
    const criteria = [];
    for (const criterion of studentRubric.criteria) {
      const raw = studentRubricScores[String(criterion.criterionId)];
      const score = raw == null || raw === '' ? Number.NaN : Number(raw);
      if (!Number.isFinite(score) || score < 0 || score > 20) {
        setStudentRubricError(`Puntúa "${criterion.name}" entre 0 y 20.`);
        return;
      }
      criteria.push({ criterionId: criterion.criterionId, score });
    }

    setStudentRubricSaving(true);
    try {
      const response = await rubricService.saveTeacherStudentRubric(
        selectedEvaluation.id,
        studentRubricTarget.studentId,
        { criteria, observation: studentRubricObservation.trim() || undefined }
      );
      setStudentRubric(response.data);
      setStudentRubricTarget(null);
      setStudentRubric(null);
      toast.success('Rúbrica guardada y nota actualizada.');
      await loadGrades();
      await loadPreview();
    } catch (err) {
      setStudentRubricError(getApiErrorMessage(err, 'No se pudo guardar la rúbrica del estudiante.'));
    } finally {
      setStudentRubricSaving(false);
    }
  };

  const filteredGrades = useMemo(
    () => grades.filter((grade) => matchesStudentQuery(grade.studentName, grade.studentCode, studentQuery)),
    [grades, studentQuery]
  );

  const filteredAttendance = useMemo(
    () => attendance.filter((record) => matchesStudentQuery(record.studentName, record.studentCode, studentQuery)),
    [attendance, studentQuery]
  );

  const exportGradesCsv = () => {
    if (filteredGrades.length === 0) return;
    downloadCsv(
      `notas_${section?.courseCode ?? 'seccion'}-${section?.sectionCode ?? ''}.csv`,
      [
        ['Código', 'Estudiante', 'Nota', 'Observación'],
        ...filteredGrades.map((grade) => [
          grade.studentCode ?? '',
          grade.studentName ?? '',
          grade.score ?? '',
          grade.observation ?? '',
        ]),
      ]
    );
    toast.success('Notas exportadas en CSV.');
  };

  const exportAttendanceCsv = () => {
    if (filteredAttendance.length === 0) return;
    downloadCsv(
      `asistencia_${section?.courseCode ?? 'seccion'}-${section?.sectionCode ?? ''}_${attendanceDate}.csv`,
      [
        ['Código', 'Estudiante', 'Estado'],
        ...filteredAttendance.map((record) => [
          record.studentCode ?? '',
          record.studentName ?? '',
          STATUS_LABELS[record.status] ?? record.status,
        ]),
      ]
    );
    toast.success('Asistencia exportada en CSV.');
  };

  const exportDirectoryCsv = () => {
    if (filteredDirectory.length === 0) return;
    downloadCsv(
      `directorio_${section?.courseCode ?? 'seccion'}-${section?.sectionCode ?? ''}.csv`,
      [
        ['Código', 'Estudiante', 'Promedio', 'Estado', 'Asistencia', 'Registros', 'Evaluaciones', 'Justificaciones'],
        ...filteredDirectory.map((row) => [
          row.code,
          row.name,
          row.average ?? '',
          row.status.label,
          row.attendanceRate == null ? '' : `${row.attendanceRate}%`,
          row.attendanceRecords,
          row.gradedCount == null ? '' : `${row.gradedCount}/${evaluations.length}`,
          row.justificationCount,
        ]),
      ]
    );
    toast.success('Directorio exportado en CSV.');
  };

  const exportActaCsv = () => {
    const details = preview?.students ?? [];
    if (details.length === 0) return;
    downloadCsv(
      `acta_${section?.courseCode ?? 'seccion'}-${section?.sectionCode ?? ''}.csv`,
      [
        ['Código', 'Estudiante', 'Promedio', 'Aprobado', 'Créditos', 'Calificadas'],
        ...details.map((student) => [
          student.studentCode,
          student.studentName,
          student.average ?? '',
          student.approved ? 'Sí' : 'No',
          student.credits,
          `${student.gradedCount}/${evaluations.length}`,
        ]),
      ]
    );
    toast.success('Acta exportada en CSV.');
  };

  const openHistory = async () => {
    setHistoryOpen(true);
    setHistoryLoading(true);
    try {
      const response = await portalService.getTeacherHistory(sectionId);
      setHistoryEntries(response.data);
    } catch {
      toast.error('No se pudo cargar el historial de la sección.');
    } finally {
      setHistoryLoading(false);
    }
  };

  const openImportModal = () => {
    setImportText('');
    setImportErrors([]);
    setImportSummary(null);
    setImportPreview([]);
    setImportModalOpen(true);
  };

  const downloadGradesTemplate = () => {
    downloadCsv(
      `plantilla_notas_${section?.courseCode ?? 'seccion'}-${section?.sectionCode ?? ''}.csv`,
      [
        ['Código', 'Estudiante', 'Nota', 'Observación'],
        ...grades.map((grade) => [
          grade.studentCode ?? '',
          grade.studentName ?? '',
          '',
          '',
        ]),
      ]
    );
    toast.success('Plantilla de notas descargada.');
  };

  const buildImportPreview = () => {
    if (!selectedEvaluation) return;
    const result = previewGradesImport(importText, selectedEvaluation.maxScore ?? 20, grades);
    setImportPreview(result.rows);
    setImportErrors(result.errors);
    setImportSummary(result.rows.length > 0
      ? `${result.rows.length} ${result.rows.length === 1 ? 'nota lista' : 'notas listas'} para aplicar`
        + (result.unknownCodes.length > 0
          ? `. ${result.unknownCodes.length} ${result.unknownCodes.length === 1 ? 'código no reconocido' : 'códigos no reconocidos'}.`
          : '.')
      : null);
  };

  const applyImportedGrades = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!selectedEvaluation || !selectedEvaluationId) return;
    if (importPreview.length === 0) {
      buildImportPreview();
      return;
    }

    const updates = new Map(importPreview.map((row) => [
      row.studentId,
      { score: row.score, observation: row.observation },
    ]));
    const previous = grades.map((grade) => ({ ...grade }));
    const merged = grades.map((grade) => {
      const update = updates.get(grade.studentId);
      if (!update) return grade;
      return {
        ...grade,
        score: update.score,
        observation: update.observation || grade.observation,
      };
    });

    setImportSaving(true);
    try {
      await portalService.saveTeacherGrades(selectedEvaluationId, merged);
      setGrades(merged);
      setGradesDirty(false);
      setGradesSavedAt(new Date().toLocaleTimeString('es-PE', { hour: '2-digit', minute: '2-digit' }));
      setImportSnapshot(previous);
      setImportModalOpen(false);
      setImportPreview([]);
      setImportText('');
      setImportSummary(null);
      toast.success(`${importPreview.length} notas importadas correctamente.`);
      await loadPreview();
    } catch (err) {
      setImportErrors([getApiErrorMessage(err, 'No se pudieron importar las notas.')]);
      toast.error('No se pudieron importar las notas.');
    } finally {
      setImportSaving(false);
    }
  };

  const undoImportedGrades = async () => {
    if (!importSnapshot || !selectedEvaluationId) return;
    setUndoingImport(true);
    try {
      await portalService.saveTeacherGrades(selectedEvaluationId, importSnapshot);
      setGrades(importSnapshot);
      setGradesDirty(false);
      setImportSnapshot(null);
      setGradesSavedAt(new Date().toLocaleTimeString('es-PE', { hour: '2-digit', minute: '2-digit' }));
      await loadPreview();
      toast.success('Importación deshecha. Se restauraron las notas anteriores.');
    } catch (err) {
      toast.error(getApiErrorMessage(err, 'No se pudo deshacer la importación.'));
    } finally {
      setUndoingImport(false);
    }
  };

  const openResolution = (justification: TeacherJustificationDto, status: 'APROBADA' | 'RECHAZADA') => {
    setResolvingJustification(justification);
    setResolutionStatus(status);
    setResolutionResponse('');
    setResolutionError(null);
  };

  const submitResolution = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!resolvingJustification) return;
    setResolutionSaving(true);
    try {
      const response = await portalService.resolveTeacherJustification(
        resolvingJustification.id,
        resolutionStatus,
        resolutionResponse.trim() || undefined
      );
      setJustifications((items) => items.map((item) =>
        item.id === response.data.id ? response.data : item
      ));
      if (resolutionStatus === 'APROBADA' && response.data.date === attendanceDate) {
        setAttendance((items) => items.map((item) =>
          item.studentId === response.data.studentId ? { ...item, status: 'JUSTIFICADO' } : item
        ));
      }
      setResolvingJustification(null);
      toast.success(
        resolutionStatus === 'APROBADA'
          ? 'Justificación aprobada y asistencia actualizada.'
          : 'Justificación rechazada.'
      );
      await loadJustifications();
    } catch (err) {
      setResolutionError(getApiErrorMessage(err, 'No se pudo resolver la justificación.'));
    } finally {
      setResolutionSaving(false);
    }
  };

  const saveGrades = async () => {
    if (!selectedEvaluationId) return;
    setSaving(true);
    try {
      await portalService.saveTeacherGrades(selectedEvaluationId, grades);
      setGradesDirty(false);
      toast.success('Notas guardadas correctamente.');
      await loadGrades();
      await loadPreview();
    } catch {
      toast.error('No se pudieron guardar las notas');
    } finally {
      setSaving(false);
    }
  };

  const toggleEvaluationPublication = async () => {
    if (!selectedEvaluation?.id) return;
    setPublishingEvaluation(true);
    try {
      const next = !selectedEvaluation.published;
      await portalService.publishTeacherEvaluation(selectedEvaluation.id, next);
      setEvaluations((items) => items.map((item) => (
        item.id === selectedEvaluation.id ? { ...item, published: next } : item
      )));
      toast.success(next ? 'Notas publicadas para los estudiantes.' : 'Notas ocultas para los estudiantes.');
    } catch {
      toast.error('No se pudo cambiar la publicación de las notas.');
    } finally {
      setPublishingEvaluation(false);
    }
  };

  const openGradeChange = (grade: GradeDto) => {
    setGradeChangeTarget(grade);
    setGradeChangeScore(grade.score != null ? String(grade.score) : '');
    setGradeChangeReason('');
    setGradeChangeError(null);
  };

  const changeGradebookScore = (studentId: number, evaluationId: number, score: number | null) => {
    const current = gradebook?.students
      .find((row) => row.studentId === studentId)
      ?.grades.find((cell) => cell.evaluationId === evaluationId);
    setGradebook((previous) => (previous
      ? applyGradebookScore(previous, studentId, evaluationId, score)
      : previous));
    setGradebookChanges((previous) => ({
      ...previous,
      [`${evaluationId}:${studentId}`]: {
        evaluationId,
        studentId,
        score,
        observation: current?.observation ?? null,
      },
    }));
    setGradebookDirty(true);
  };

  const saveGradebook = async () => {
    const changes = Object.values(gradebookChanges);
    if (changes.length === 0 || gradebookSaving) return;
    setGradebookSaving(true);
    try {
      const response = await portalService.saveTeacherGradebook(sectionId, changes);
      setGradebook(response.data.gradebook);
      setGradebookChanges({});
      setGradebookDirty(false);
      setGradebookSavedAt(new Date().toLocaleTimeString('es-PE', { hour: '2-digit', minute: '2-digit' }));
      const { created, updated, cleared, reactivated } = response.data;
      toast.success(
        `Libro guardado: ${created} nuevas, ${updated} modificadas, ${cleared} retiradas`
        + (reactivated > 0 ? ` y ${reactivated} reactivadas.` : '.')
      );
    } catch (err) {
      toast.error(getApiErrorMessage(err, 'No se pudo guardar el libro de notas.'));
    } finally {
      setGradebookSaving(false);
    }
  };

  const exportGradebookCsv = () => {
    if (!gradebook) return;
    downloadCsv(gradebookFileName(gradebook), buildGradebookCsv(gradebook), ';');
  };

  const exportGradebookXlsx = async () => {
    setExportingGradebookXlsx(true);
    try {
      const filename = await reportService.exportGradebookXlsx(sectionId);
      toast.success(`Libro exportado: ${filename}`);
    } catch {
      toast.error('No se pudo exportar el libro en Excel.');
    } finally {
      setExportingGradebookXlsx(false);
    }
  };

  useEffect(() => {
    const handleShortcut = (event: KeyboardEvent) => {
      if (!(event.ctrlKey || event.metaKey) || event.key.toLowerCase() !== 's') return;
      event.preventDefault();
      if (event.repeat) return;
      if (tab === 'gradebook' && gradebookDirty && !gradebookSaving) {
        void saveGradebook();
      } else if (tab === 'grades' && gradesDirty && !closed && !saving && selectedEvaluationId) {
        void saveGrades();
      }
    };
    window.addEventListener('keydown', handleShortcut);
    return () => window.removeEventListener('keydown', handleShortcut);
  });

  const openGradebookStudent = (studentId: number) => {
    const row = directoryRows.find((item) => item.id === studentId);
    if (row) setSelectedStudent(row);
  };

  const requestGradebookChange = (studentId: number, evaluationId: number) => {
    const row = gradebook?.students.find((item) => item.studentId === studentId);
    const cell = row?.grades.find((item) => item.evaluationId === evaluationId);
    const evaluation = evaluations.find((item) => item.id === evaluationId);
    if (!row || !evaluation) return;
    setSelectedEvaluationId(evaluationId);
    openGradeChange({
      studentId,
      studentName: row.studentName,
      studentCode: row.studentCode,
      evaluationId,
      score: cell?.score ?? null,
      observation: cell?.observation ?? undefined,
    });
  };

  const submitGradeChange = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!selectedEvaluation?.id || !gradeChangeTarget) return;
    const score = Number(gradeChangeScore);
    const max = selectedEvaluation.maxScore ?? 20;
    if (!Number.isFinite(score) || score < 0 || score > max) {
      setGradeChangeError(`La nota debe estar entre 0 y ${max}.`);
      return;
    }
    if (gradeChangeReason.trim().length < 10) {
      setGradeChangeError('Describe el motivo con al menos 10 caracteres.');
      return;
    }
    setGradeChangeSaving(true);
    try {
      const response = await approvalService.createGradeChange(
        selectedEvaluation.id,
        gradeChangeTarget.studentId,
        { newScore: score, reason: gradeChangeReason.trim() }
      );
      setTeacherRequests((items) => [response.data, ...items]);
      setGradeChangeTarget(null);
      toast.success('Solicitud de cambio de nota registrada.');
    } catch (err) {
      setGradeChangeError(getApiErrorMessage(err, 'No se pudo registrar la solicitud.'));
    } finally {
      setGradeChangeSaving(false);
    }
  };

  const openActRequest = () => {
    setActRequestReason('');
    setActRequestError(null);
    setActRequestOpen(true);
  };

  const submitActRequest = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (actRequestReason.trim().length < 10) {
      setActRequestError('Describe el motivo con al menos 10 caracteres.');
      return;
    }
    setActRequestSaving(true);
    try {
      const response = await approvalService.createActaRectification(sectionId, {
        reason: actRequestReason.trim(),
      });
      setTeacherRequests((items) => [response.data, ...items]);
      setActRequestOpen(false);
      toast.success('Solicitud de rectificación registrada.');
    } catch (err) {
      setActRequestError(getApiErrorMessage(err, 'No se pudo registrar la solicitud.'));
    } finally {
      setActRequestSaving(false);
    }
  };

  const saveAttendance = async () => {
    setSaving(true);
    try {
      await portalService.saveTeacherAttendance(sectionId, attendanceDate, attendance);
      setAttendanceDirty(false);
      toast.success('Asistencia guardada correctamente.');
      await load();
    } catch {
      toast.error('No se pudo guardar la asistencia');
    } finally {
      setSaving(false);
    }
  };

  const openActClosureRequest = () => {
    setActClosureReason('');
    setActClosureError(null);
    setActClosureOpen(true);
  };

  const submitActClosureRequest = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (actClosureReason.trim().length < 10) {
      setActClosureError('Describe el motivo con al menos 10 caracteres.');
      return;
    }
    setActClosureSaving(true);
    try {
      const response = await approvalService.createActaClosureRequest(sectionId, {
        reason: actClosureReason.trim(),
      });
      setTeacherRequests((items) => [response.data, ...items]);
      setActClosureOpen(false);
      toast.success('Solicitud de cierre de acta registrada. Coordinación deberá aprobarla.');
    } catch (err) {
      setActClosureError(getApiErrorMessage(err, 'No se pudo registrar la solicitud.'));
    } finally {
      setActClosureSaving(false);
    }
  };

  const reloadSectionRequests = useCallback(async () => {
    try {
      const response = await approvalService.getSectionRequests(sectionId);
      setTeacherRequests(response.data);
    } catch {
      // La recarga es complementaria; el usuario puede refrescar la sección.
    }
  }, [sectionId]);

  const openGradeReview = (request: TeacherRequestDto, decision: 'approve' | 'reject') => {
    setReviewTarget(request);
    setReviewDecision(decision);
    setReviewScore(request.oldScore != null ? String(request.oldScore) : '');
    setReviewResponse('');
    setReviewError(null);
  };

  const submitGradeReview = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const target = reviewTarget;
    if (!target) return;
    const max = target.evaluationId
      ? evaluations.find((evaluation) => evaluation.id === target.evaluationId)?.maxScore ?? 20
      : 20;
    if (reviewDecision === 'approve') {
      const score = Number(reviewScore);
      if (!Number.isFinite(score) || score < 0 || score > max) {
        setReviewError(`La nota debe estar entre 0 y ${max}.`);
        return;
      }
      if (target.oldScore != null && Number(target.oldScore) === score) {
        setReviewError('La nueva nota debe ser distinta a la nota actual.');
        return;
      }
    } else if (!reviewResponse.trim()) {
      setReviewError('Indica el motivo del rechazo para el estudiante.');
      return;
    }
    setReviewSaving(true);
    try {
      const response = await approvalService.resolveGradeReview(target.id, {
        approve: reviewDecision === 'approve',
        newScore: reviewDecision === 'approve' ? Number(reviewScore) : undefined,
        response: reviewResponse.trim() || undefined,
      });
      setGradeReviews((items) => items.map((item) => item.id === target.id ? response.data : item));
      if (reviewDecision === 'approve') {
        await reloadSectionRequests();
        toast.success('Revisión aprobada y enviada a coordinación.');
      } else {
        toast.success('Revisión rechazada.');
      }
      setReviewTarget(null);
    } catch (err) {
      setReviewError(getApiErrorMessage(err, 'No se pudo resolver la revisión.'));
    } finally {
      setReviewSaving(false);
    }
  };

  const removeEvaluation = async () => {
    if (!selectedEvaluation?.id) return;
    const evaluationId = selectedEvaluation.id;
    const ok = await confirm({
      title: 'Eliminar evaluación',
      message: `Se eliminarán la evaluación "${selectedEvaluation.name}" y sus notas asociadas.`,
      confirmLabel: 'Eliminar',
      variant: 'danger',
    });
    if (!ok) return;

    setDeletingEvaluation(true);
    try {
      await portalService.deleteTeacherEvaluation(evaluationId);
      const response = await portalService.getTeacherEvaluations(sectionId);
      setEvaluations(response.data);
      setSelectedEvaluationId(response.data[0]?.id ?? 0);
      setGrades([]);
      setGradesDirty(false);
      setGradesSavedAt(null);
      await loadPreview();
      toast.success('Evaluación eliminada correctamente.');
    } catch (err) {
      toast.error(getApiErrorMessage(err, 'No se pudo eliminar la evaluación.'));
    } finally {
      setDeletingEvaluation(false);
    }
  };

  const exportActaPdf = async () => {
    setExportingActa(true);
    try {
      const filename = await reportService.exportTeacherActa(sectionId);
      toast.success(`Acta generada: ${filename}`);
    } catch {
      toast.error('No se pudo generar el acta en PDF.');
    } finally {
      setExportingActa(false);
    }
  };

  const exportSectionPdf = async () => {
    setExportingReport(true);
    try {
      const filename = await reportService.exportSectionReport(sectionId);
      toast.success(`Reporte generado: ${filename}`);
    } catch {
      toast.error('No se pudo generar el reporte de la sección.');
    } finally {
      setExportingReport(false);
    }
  };

  const downloadMaterialFile = async (material: PortalMaterialDto) => {
    try {
      await fileService.downloadAttachment('materials', material.id, material.attachmentName ?? 'material');
    } catch {
      toast.error('No se pudo descargar el archivo del material.');
    }
  };

  const downloadSubmissionFile = async (submission: PortalSubmissionDto) => {
    try {
      await fileService.downloadAttachment(
        'submissions',
        submission.id,
        submission.attachmentName ?? 'entrega'
      );
    } catch {
      toast.error('No se pudo descargar el archivo de la entrega.');
    }
  };

  const downloadJustificationFile = async (justification: TeacherJustificationDto) => {
    try {
      await fileService.downloadAttachment(
        'justifications',
        justification.id,
        justification.attachmentName ?? 'sustento'
      );
    } catch {
      toast.error('No se pudo descargar el sustento de la justificación.');
    }
  };

  if (loading) {
    return <LoadingSpinner message="Cargando sección..." />;
  }

  if (!section) {
    return null;
  }

  return (
    <div className="page-stack teacher-section-page">
      <PageHeader
        title={`${section.courseCode}-${section.sectionCode}`}
        subtitle={`${section.courseName} · ${section.periodCode} · ${section.students.length} estudiantes`}
        icon={<ClipboardList size={26} color="#ffffff" />}
        breadcrumbs={[{ label: 'Mi espacio' }, { label: 'Mis secciones' }, { label: section.courseCode }]}
        stats={[
          {
            label: section.students.length === 1 ? 'Estudiante' : 'Estudiantes',
            value: section.students.length,
          },
          {
            label: evaluations.length === 1 ? 'Evaluación' : 'Evaluaciones',
            value: evaluations.length,
          },
          {
            label: 'Acta',
            value: acta?.status === 'CERRADA' ? 'Cerrada' : acta?.status === 'ABIERTA' ? 'Abierta' : '—',
          },
        ]}
        actions={
          <>
            <Button
              variant="secondary"
              size="sm"
              onClick={() => setPaletteOpen(true)}
              leftIcon={<Search size={15} />}
              aria-keyshortcuts="Control+K Meta+K"
              title="Buscar pestaña, estudiante o acción (Ctrl+K)"
            >
              Buscar <kbd className="command-trigger__kbd">Ctrl K</kbd>
            </Button>
            <Button
              variant="secondary"
              size="sm"
              onClick={openHistory}
              leftIcon={<History size={15} />}
            >
              Historial
            </Button>
            <Button
              variant="secondary"
              size="sm"
              onClick={exportSectionPdf}
              isLoading={exportingReport}
              leftIcon={<Download size={15} />}
            >
              Reporte PDF
            </Button>
            <Button variant="secondary" size="sm" onClick={() => void leaveSection()} leftIcon={<ArrowLeft size={15} />}>
              Volver
            </Button>
          </>
        }
      />

      <div
        className="academic-tabs academic-tabs--sticky"
        role="tablist"
        aria-label="Gestión de la sección"
        onKeyDown={(event) => void handleTabKeyDown(event)}
      >
        {sectionTabs.map((item) => (
          <button
            key={item.key}
            type="button"
            role="tab"
            id={`section-tab-${item.key}`}
            aria-controls={`section-panel-${item.key}`}
            aria-selected={tab === item.key}
            tabIndex={tab === item.key ? 0 : -1}
            className={`academic-tab${tab === item.key ? ' active' : ''}`}
            onClick={() => void changeTab(item.key)}
          >
            {item.icon} {item.label}
            {item.count ? <span className="academic-tab__count">{item.count}</span> : null}
          </button>
        ))}
      </div>

      {SECTION_TAB_KEYS.filter((key) => key !== tab).map((key) => (
        <div key={key} id={`section-panel-${key}`} hidden />
      ))}

      {tab === 'grades' && (
        <div
          className="glass-panel"
          id="section-panel-grades"
          role="tabpanel"
          aria-labelledby="section-tab-grades"
        >
          <SectionHeader
            compact
            icon={<Pencil size={18} />}
            eyebrow="Calificación"
            title="Notas de la sección"
            description="Selecciona una evaluación y registra la nota de cada estudiante."
            aside={
              <Badge variant="outline" size="sm">
                {section.students.length} {section.students.length === 1 ? 'estudiante' : 'estudiantes'}
              </Badge>
            }
          />

          <div className="section-commandbar" aria-label="Acciones de evaluación">
            <div className="section-commandbar__group">
              <span className="section-commandbar__label">Evaluación</span>
              <Select
                aria-label="Evaluación"
                style={{ ...academicInputStyle, minWidth: '220px' }}
                value={selectedEvaluationId || ''}
                onChange={(event) => changeEvaluation(Number(event.target.value))}
              >
                <option value="">— Evaluación —</option>
                {evaluations.map((evaluation) => <option key={evaluation.id} value={evaluation.id}>{evaluation.name} ({evaluation.weight}%)</option>)}
              </Select>
            </div>

            <div className="section-commandbar__actions section-commandbar__actions--stacked">
              {!closed && (
                <Button
                  size="sm"
                  variant="secondary"
                  leftIcon={<Plus size={14} />}
                  onClick={() => openEvaluationModal()}
                >
                  Nueva evaluación
                </Button>
              )}
              {selectedEvaluation && !closed && (
                <Button
                  size="sm"
                  variant="ghost"
                  leftIcon={<Pencil size={14} />}
                  onClick={() => openEvaluationModal(selectedEvaluation)}
                >
                  Editar
                </Button>
              )}
              {selectedEvaluation && (
                <Button
                  size="sm"
                  variant="ghost"
                  leftIcon={<Star size={14} />}
                  onClick={openRubricModal}
                  isLoading={rubricLoading}
                >
                  Rúbrica
                </Button>
              )}
              {selectedEvaluation && !closed && (
                <Button
                  size="sm"
                  variant="ghost"
                  leftIcon={<Trash2 size={14} />}
                  onClick={removeEvaluation}
                  isLoading={deletingEvaluation}
                >
                  Eliminar
                </Button>
              )}
              {selectedEvaluation && !closed && (
                <Button
                  size="sm"
                  variant="ghost"
                  leftIcon={<Upload size={14} />}
                  onClick={openImportModal}
                >
                  Importar CSV
                </Button>
              )}
              {importSnapshot && !closed && (
                <Button
                  size="sm"
                  variant="ghost"
                  leftIcon={<Undo2 size={14} />}
                  onClick={undoImportedGrades}
                  isLoading={undoingImport}
                >
                  Deshacer importación
                </Button>
              )}
              <Button
                size="sm"
                variant="ghost"
                leftIcon={<Download size={14} />}
                onClick={exportGradesCsv}
                disabled={filteredGrades.length === 0}
              >
                CSV
              </Button>
            </div>

            <div className="section-commandbar__primary">
              {gradesAutoSaving ? (
                <Badge variant="info" size="sm">Guardando…</Badge>
              ) : gradesDirty ? (
                <Badge variant="warning" size="sm">Sin guardar</Badge>
              ) : gradesSavedAt ? (
                <Badge variant="success" size="sm" dot>Guardado {gradesSavedAt}</Badge>
              ) : null}
              {selectedEvaluation && (
                <Badge variant={selectedEvaluation.published ? 'success' : 'outline'} size="sm">
                  {selectedEvaluation.published ? 'Notas visibles' : 'Notas ocultas'}
                </Badge>
              )}
              {selectedEvaluation && !closed && (
                <Button
                  size="sm"
                  variant="secondary"
                  onClick={toggleEvaluationPublication}
                  isLoading={publishingEvaluation}
                >
                  {selectedEvaluation.published ? 'Ocultar notas' : 'Publicar notas'}
                </Button>
              )}
              {selectedEvaluation && !closed && (
                <Button size="sm" onClick={saveGrades} isLoading={saving}>Guardar notas</Button>
              )}
            </div>
          </div>

          {grades.length > 0 && (
            <div className="section-toolbar">
              <div className="search-box">
                <Search size={15} color="var(--text-muted)" aria-hidden="true" />
                <input
                  type="search"
                  value={studentQuery}
                  onChange={(event) => setStudentQuery(event.target.value)}
                  placeholder="Buscar estudiante por nombre o código..."
                  aria-label="Buscar estudiante en las notas"
                />
              </div>
              {studentQuery && (
                <Button size="sm" variant="ghost" onClick={() => setStudentQuery('')}>
                  Limpiar
                </Button>
              )}
            </div>
          )}

          {selectedEvaluation && (
            <div className="section-summary-grid">
              <div className="section-summary-card">
                <span>Calificados</span>
                <strong>{gradeTotals.graded}/{gradeTotals.total}</strong>
                <small>{gradeTotals.pending} pendientes</small>
              </div>
              <div className="section-summary-card">
                <span>Promedio</span>
                <strong>{gradeTotals.average ?? '—'}</strong>
                <small>de {selectedEvaluation.maxScore} puntos</small>
              </div>
              <div className="section-summary-card">
                <span>Peso de la evaluación</span>
                <strong>{selectedEvaluation.weight}%</strong>
                <small>Peso total de la sección: {totalWeight}%</small>
              </div>
            </div>
          )}

          {closed && (
            <p className="section-callout is-success">
              Acta cerrada: la planilla de notas es de solo lectura.
            </p>
          )}

          <div className="data-table-wrap" role="region" aria-label="Tabla de datos" tabIndex={0}>
            <table className="data-table data-table--stack">
              <colgroup>
              <col style={{ width: '12%' }} />
              <col style={{ width: '32%' }} />
              <col style={{ width: '18%' }} />
              <col style={{ width: '24%' }} />
              <col style={{ width: '14%' }} />
              </colgroup>
              <thead><tr><th>Código</th><th>Estudiante</th><th>Nota (0–{selectedEvaluation?.maxScore ?? 20})</th><th>Observación</th><th>Acción</th></tr></thead>
              <tbody>
                {filteredGrades.map((grade) => {
                  const pendingChange = teacherRequests.find((request) => (
                    request.type === 'CAMBIO_NOTA'
                    && request.evaluationId === selectedEvaluation?.id
                    && request.studentId === grade.studentId
                    && request.status === 'PENDIENTE'
                  ));
                  return (
                  <tr key={grade.studentId}>
                    <td className="cell-mono">{grade.studentCode}</td>
                    <td>{grade.studentName}</td>
                    <td style={{ maxWidth: '110px' }}>
                      <input style={academicInputStyle} type="number" min={0} max={selectedEvaluation?.maxScore ?? 20} step={0.01}
                        aria-label={`Nota de ${grade.studentName}`}
                        value={grade.score ?? ''} disabled={closed}
                        onChange={(event) => {
                          const value = event.target.value === '' ? null : Number(event.target.value);
                          setGrades((items) => items.map((item) => item.studentId === grade.studentId ? { ...item, score: value } : item));
                          setGradesDirty(true);
                          setImportSnapshot(null);
                        }} />
                    </td>
                    <td>
                      <input style={academicInputStyle} value={grade.observation ?? ''} disabled={closed}
                        aria-label={`Observación de ${grade.studentName}`}
                        onChange={(event) => {
                          setGrades((items) => items.map((item) => item.studentId === grade.studentId ? { ...item, observation: event.target.value } : item));
                          setGradesDirty(true);
                          setImportSnapshot(null);
                        }} />
                    </td>
                    <td>
                      {closed ? (
                        pendingChange ? (
                          <Badge variant="warning" size="sm">Pendiente</Badge>
                        ) : (
                          <Button size="sm" variant="ghost" onClick={() => openGradeChange(grade)}>
                            Solicitar cambio
                          </Button>
                        )
                      ) : (
                        <Button
                          size="sm"
                          variant="ghost"
                          leftIcon={<Star size={14} />}
                          onClick={() => void openStudentRubric(grade)}
                        >
                          Rúbrica
                        </Button>
                      )}
                    </td>
                  </tr>
                  );
                })}
                {filteredGrades.length === 0 && <tr>
                  <td colSpan={5}>
                    <EmptyState
                      compact
                      icon={<Pencil size={22} />}
                      title={grades.length === 0 ? 'Sin notas para mostrar' : 'Sin coincidencias'}
                      description={grades.length === 0
                        ? 'Selecciona una evaluación y verifica que la sección tenga estudiantes matriculados.'
                        : 'Prueba con otro nombre o código de estudiante.'}
                      action={grades.length > 0 ? (
                        <Button size="sm" variant="ghost" onClick={() => setStudentQuery('')}>Limpiar búsqueda</Button>
                      ) : undefined}
                    />
                  </td>
                </tr>}
              </tbody>
            </table>
          </div>

          <section className="approval-panel" aria-label="Revisiones de notas">
            <div className="approval-panel__head">
              <div>
                <h4 className="approval-panel__title">Revisiones de notas</h4>
                <p className="approval-panel__subtitle">
                  {gradeReviewsLoading
                    ? 'Cargando revisiones…'
                    : 'Solicitudes enviadas por los estudiantes sobre evaluaciones publicadas.'}
                </p>
              </div>
              <Badge variant="outline" size="sm">
                {gradeReviews.filter((review) => review.status === 'PENDIENTE').length} pendientes
              </Badge>
            </div>
            {gradeReviewsLoading ? (
              <p className="section-callout is-info" style={{ margin: 0 }}>Cargando revisiones de notas…</p>
            ) : gradeReviews.length === 0 ? (
              <p className="section-callout is-info" style={{ margin: 0 }}>
                No hay solicitudes de revisión de notas para esta sección.
              </p>
            ) : (
              <ul className="teacher-request-list">
                {gradeReviews.map((review) => (
                  <li className="teacher-request-item" key={review.id}>
                    <div className="teacher-request-item__body">
                      <strong>
                        {review.evaluationName ?? 'Evaluación'}
                        {review.studentName ? ` · ${review.studentName}` : ''}
                      </strong>
                      <span>
                        Nota actual: {review.oldScore ?? '—'} / {review.evaluationId
                          ? evaluations.find((evaluation) => evaluation.id === review.evaluationId)?.maxScore ?? 20
                          : 20}
                        {review.newScore != null ? ` → propuesta ${review.newScore}` : ''}
                      </span>
                      <span>{review.reason}</span>
                      {review.response && (
                        <span className="teacher-request-item__response">Respuesta: {review.response}</span>
                      )}
                    </div>
                    <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'flex-end', gap: '6px' }}>
                      <Badge
                        variant={review.status === 'APROBADA' ? 'success' : review.status === 'RECHAZADA' ? 'danger' : 'warning'}
                        size="sm"
                      >
                        {review.status === 'APROBADA' ? 'Aprobada' : review.status === 'RECHAZADA' ? 'Rechazada' : 'Pendiente'}
                      </Badge>
                      {review.status === 'PENDIENTE' && (
                        <div className="approval-card__actions">
                          <Button size="sm" onClick={() => openGradeReview(review, 'approve')}>
                            Aprobar
                          </Button>
                          <Button size="sm" variant="secondary" onClick={() => openGradeReview(review, 'reject')}>
                            Rechazar
                          </Button>
                        </div>
                      )}
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </section>
        </div>
      )}

      {tab === 'gradebook' && (
        <div
          className="glass-panel"
          id="section-panel-gradebook"
          role="tabpanel"
          aria-labelledby="section-tab-gradebook"
        >
          <GradebookPanel
            evaluations={gradebookEvaluations}
            rows={gradebookRows}
            minimumGrade={gradebook?.minimumGrade ?? preview?.minimumGrade}
            loading={gradebookLoading}
            readOnly={gradebook ? !gradebook.editable : closed}
            dirty={gradebookDirty}
            saving={gradebookSaving}
            savedAt={gradebookSavedAt}
            query={gradebookQuery}
            onQueryChange={setGradebookQuery}
            onScoreChange={changeGradebookScore}
            onSave={saveGradebook}
            onExportCsv={exportGradebookCsv}
            onExportXlsx={exportGradebookXlsx}
            exportingXlsx={exportingGradebookXlsx}
            onOpenStudent={openGradebookStudent}
            onRequestChange={requestGradebookChange}
          />
        </div>
      )}

      {tab === 'attendance' && (
        <div
          className="glass-panel"
          id="section-panel-attendance"
          role="tabpanel"
          aria-labelledby="section-tab-attendance"
        >
          <SectionHeader
            compact
            icon={<UserCheck size={18} />}
            eyebrow="Asistencia"
            title="Control de asistencia"
            description="Registra la asistencia de la sección para la fecha seleccionada."
            aside={
              <Badge variant="outline" size="sm">
                {attendance.length} {attendance.length === 1 ? 'estudiante' : 'estudiantes'}
              </Badge>
            }
          />

          <div className="section-commandbar" aria-label="Acciones de asistencia">
            <div className="section-commandbar__group">
              <span className="section-commandbar__label">Fecha</span>
              <DatePicker
                style={{ ...academicInputStyle, width: 'auto' }}
                ariaLabel="Fecha de asistencia"
                max={localTodayISO()}
                value={attendanceDate}
                onChange={changeAttendanceDate}
              />
            </div>

            <div className="section-commandbar__actions">
              {pendingJustifications.length > 0 && (
                <Badge variant="warning" size="sm" dot>
                  {pendingJustifications.length} {pendingJustifications.length === 1 ? 'justificación' : 'justificaciones'}
                </Badge>
              )}
              <Button
                size="sm"
                variant="ghost"
                leftIcon={<Download size={14} />}
                onClick={exportAttendanceCsv}
                disabled={filteredAttendance.length === 0}
              >
                CSV
              </Button>
            </div>

            <div className="section-commandbar__primary">
              {attendanceAutoSaving ? (
                <Badge variant="info" size="sm">Guardando…</Badge>
              ) : attendanceDirty ? (
                <Badge variant="warning" size="sm">Sin guardar</Badge>
              ) : attendanceSavedAt ? (
                <Badge variant="success" size="sm" dot>Guardado {attendanceSavedAt}</Badge>
              ) : null}
              {!closed && <Button size="sm" onClick={saveAttendance} isLoading={saving}>Guardar asistencia</Button>}
            </div>
          </div>

          {attendance.length > 0 && (
            <div className="section-toolbar">
              <div className="search-box">
                <Search size={15} color="var(--text-muted)" aria-hidden="true" />
                <input
                  type="search"
                  value={studentQuery}
                  onChange={(event) => setStudentQuery(event.target.value)}
                  placeholder="Buscar estudiante por nombre o código..."
                  aria-label="Buscar estudiante en la asistencia"
                />
              </div>
              {studentQuery && (
                <Button size="sm" variant="ghost" onClick={() => setStudentQuery('')}>
                  Limpiar
                </Button>
              )}
            </div>
          )}

          {attendance.length > 0 && (
            <>
              <div className="section-summary-grid">
                <div className="section-summary-card">
                  <span>Presentes</span>
                  <strong>{attendanceTotals.present}</strong>
                  <small>{attendanceTotals.total} estudiantes</small>
                </div>
                <div className="section-summary-card">
                  <span>Tardanzas</span>
                  <strong>{attendanceTotals.late}</strong>
                  <small>Llegadas tarde</small>
                </div>
                <div className="section-summary-card">
                  <span>Justificados</span>
                  <strong>{attendanceTotals.justified}</strong>
                  <small>Con justificación</small>
                </div>
                <div className="section-summary-card">
                  <span>Ausentes</span>
                  <strong>{attendanceTotals.absent}</strong>
                  <small>Sin asistencia</small>
                </div>
                <div className="section-summary-card">
                  <span>Asistencia</span>
                  <strong className={attendanceTotals.rate != null && attendanceTotals.rate < 75 ? 'is-warning' : 'is-success'}>
                    {attendanceTotals.rate == null ? '—' : `${attendanceTotals.rate}%`}
                  </strong>
                  <small>Del total registrado</small>
                </div>
              </div>
              {!closed && (
                <div className="section-toolbar">
                  <span className="section-toolbar__label">Acciones rápidas</span>
                  <Button size="sm" variant="ghost" onClick={() => setAllAttendance('PRESENTE')}>
                    Marcar presentes
                  </Button>
                  <Button size="sm" variant="ghost" onClick={() => setAllAttendance('AUSENTE')}>
                    Marcar ausentes
                  </Button>
                </div>
              )}
            </>
          )}

          <div className="data-table-wrap" role="region" aria-label="Tabla de datos" tabIndex={0}>
            <table className="data-table data-table--stack">
              <colgroup>
              <col style={{ width: '14%' }} />
              <col style={{ width: '54%' }} />
              <col style={{ width: '32%' }} />
              </colgroup>
              <thead><tr><th>Código</th><th>Estudiante</th><th>Estado</th></tr></thead>
              <tbody>
                {filteredAttendance.map((record) => (
                  <tr key={record.studentId}>
                    <td className="cell-mono">{record.studentCode}</td>
                    <td>{record.studentName}</td>
                    <td>
                      <Select
                        style={academicInputStyle}
                        value={record.status}
                        disabled={closed}
                        aria-label={`Estado de asistencia de ${record.studentName}`}
                        onChange={(event) => {
                          setAttendance((items) => items.map((item) => item.studentId === record.studentId ? { ...item, status: event.target.value } : item));
                          setAttendanceDirty(true);
                        }}
                      >
                        {STATUSES.map((status) => <option key={status} value={status}>{STATUS_LABELS[status] ?? status}</option>)}
                      </Select>
                    </td>
                  </tr>
                ))}
                {filteredAttendance.length === 0 && <tr>
                  <td colSpan={3}>
                    <EmptyState
                      compact
                      icon={<UserCheck size={22} />}
                      title={attendance.length === 0 ? 'Sin estudiantes matriculados' : 'Sin coincidencias'}
                      description={attendance.length === 0
                        ? 'La sección todavía no tiene estudiantes para registrar asistencia.'
                        : 'Prueba con otro nombre o código de estudiante.'}
                      action={attendance.length > 0 ? (
                        <Button size="sm" variant="ghost" onClick={() => setStudentQuery('')}>Limpiar búsqueda</Button>
                      ) : undefined}
                    />
                  </td>
                </tr>}
              </tbody>
            </table>
          </div>

          {justifications.length > 0 && (
            <section className="approval-panel" aria-label="Justificaciones de asistencia">
              <div className="approval-panel__head">
                <div>
                  <h4 className="approval-panel__title">Justificaciones de asistencia</h4>
                  <p className="approval-panel__subtitle">
                    Solicitudes enviadas por los estudiantes para ausencias y tardanzas.
                  </p>
                </div>
                <Badge variant={pendingJustifications.length > 0 ? 'warning' : 'outline'} size="sm">
                  {pendingJustifications.length} {pendingJustifications.length === 1 ? 'pendiente' : 'pendientes'}
                </Badge>
              </div>

              <ul className="justification-list">
                {[...pendingJustifications, ...resolvedJustifications].map((justification) => (
                  <li
                    className={`justification-row is-${justification.status.toLowerCase()}`}
                    key={justification.id}
                  >
                    <div className="justification-row__main">
                      <div className="justification-row__head">
                        <strong className="justification-row__student">
                          {justification.studentName}
                        </strong>
                        <span className="justification-row__code">{justification.studentCode}</span>
                        <Badge
                          variant={JUSTIFICATION_VARIANTS[justification.status as keyof typeof JUSTIFICATION_VARIANTS] ?? 'outline'}
                          size="sm"
                        >
                          {JUSTIFICATION_LABELS[justification.status] ?? justification.status}
                        </Badge>
                        <span className="justification-row__date">
                          {formatShortDate(justification.date)}
                          <span className="justification-row__sep">·</span>
                          Registro: {STATUS_LABELS[justification.attendanceStatus] ?? justification.attendanceStatus}
                        </span>
                      </div>
                      <p className="justification-row__reason">{justification.reason}</p>
                      {justification.response && (
                        <p className="justification-row__response">
                          <span>Respuesta</span>
                          {justification.response}
                        </p>
                      )}
                    </div>
                    <div className="justification-row__side">
                      {justification.attachmentName && (
                        <Button
                          size="sm"
                          variant="ghost"
                          leftIcon={<Paperclip size={14} />}
                          onClick={() => downloadJustificationFile(justification)}
                        >
                          {justification.attachmentName}
                        </Button>
                      )}
                      {justification.status === 'PENDIENTE' && !closed ? (
                        <div className="justification-row__actions">
                          <Button
                            size="sm"
                            leftIcon={<CheckCircle2 size={14} />}
                            onClick={() => openResolution(justification, 'APROBADA')}
                          >
                            Aprobar
                          </Button>
                          <Button
                            size="sm"
                            variant="danger"
                            onClick={() => openResolution(justification, 'RECHAZADA')}
                          >
                            Rechazar
                          </Button>
                        </div>
                      ) : (
                        <span className="justification-row__state">
                          {justification.status === 'PENDIENTE' ? 'Acta cerrada' : 'Resuelta'}
                        </span>
                      )}
                    </div>
                  </li>
                ))}
              </ul>
            </section>
          )}

          <details className="section-history">
            <summary>
              <span>Resumen acumulado de asistencia</span>
              <Badge variant="outline" size="sm">
                {attendanceHistory.length} {attendanceHistory.length === 1 ? 'registro' : 'registros'}
              </Badge>
            </summary>
            {attendanceHistoryTotals.length === 0 ? (
              <EmptyState
                compact
                icon={<UserCheck size={22} />}
                title="Sin historial de asistencia"
                description="Aún no hay asistencias registradas en esta sección."
              />
            ) : (
              <div className="data-table-wrap" role="region" aria-label="Tabla de datos" tabIndex={0}>
                <table className="data-table data-table--stack">
                  <thead>
                    <tr>
                      <th>Estudiante</th>
                      <th>P</th>
                      <th>A</th>
                      <th>T</th>
                      <th>J</th>
                      <th>Asistencia</th>
                    </tr>
                  </thead>
                  <tbody>
                    {attendanceHistoryTotals.map((student) => (
                      <tr key={student.studentId}>
                        <td><span className="cell-mono">{student.studentCode}</span> · {student.studentName}</td>
                        <td>{student.present}</td>
                        <td>{student.absent}</td>
                        <td>{student.late}</td>
                        <td>{student.justified}</td>
                        <td>
                          <strong className={student.rate != null && student.rate < 75 ? 'is-warning-text' : 'is-success-text'}>
                            {student.rate == null ? '—' : `${student.rate}%`}
                          </strong>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </details>
        </div>
      )}

      {tab === 'students' && (
        <div
          className="glass-panel"
          id="section-panel-students"
          role="tabpanel"
          aria-labelledby="section-tab-students"
        >
          <SectionHeader
            compact
            icon={<Users size={18} />}
            eyebrow="Directorio"
            title="Estudiantes de la sección"
            description="Consulta el avance académico y la asistencia de cada estudiante."
            aside={
              <Badge variant="outline" size="sm">
                {section.students.length} {section.students.length === 1 ? 'estudiante' : 'estudiantes'}
              </Badge>
            }
          />

          <div className="section-summary-grid">
            <div className="section-summary-card">
              <span>Matriculados</span>
              <strong>{section.students.length}</strong>
              <small>En la sección</small>
            </div>
            <div className="section-summary-card">
              <span>Aprobados</span>
              <strong className="is-success-text">{directoryStats.approved}</strong>
              <small>Con promedio aprobatorio</small>
            </div>
            <div className="section-summary-card">
              <span>En riesgo</span>
              <strong className={directoryStats.atRisk > 0 ? 'is-warning-text' : 'is-success-text'}>
                {directoryStats.atRisk}
              </strong>
              <small>Promedio o asistencia baja</small>
            </div>
            <div className="section-summary-card">
              <span>Asistencia promedio</span>
              <strong className={directoryStats.attendance != null && directoryStats.attendance < 75 ? 'is-warning-text' : 'is-success-text'}>
                {directoryStats.attendance == null ? '—' : `${directoryStats.attendance}%`}
              </strong>
              <small>Del historial registrado</small>
            </div>
          </div>

          {section.students.length > 0 && (
            <div className="section-toolbar">
              <div className="search-box">
                <Search size={15} color="var(--text-muted)" aria-hidden="true" />
                <input
                  type="search"
                  value={directoryQuery}
                  onChange={(event) => setDirectoryQuery(event.target.value)}
                  placeholder="Buscar estudiante por nombre o código..."
                  aria-label="Buscar estudiante en el directorio"
                />
              </div>
              {directoryQuery && (
                <Button size="sm" variant="ghost" onClick={() => setDirectoryQuery('')}>
                  Limpiar
                </Button>
              )}
              <Button
                size="sm"
                variant="ghost"
                leftIcon={<Download size={14} />}
                onClick={exportDirectoryCsv}
                disabled={filteredDirectory.length === 0}
              >
                CSV
              </Button>
            </div>
          )}

          <div className="data-table-wrap" role="region" aria-label="Tabla de datos" tabIndex={0}>
            <table className="data-table data-table--stack">
              <colgroup>
                <col style={{ width: '12%' }} />
                <col style={{ width: '24%' }} />
                <col style={{ width: '9%' }} />
                <col style={{ width: '12%' }} />
                <col style={{ width: '13%' }} />
                <col style={{ width: '14%' }} />
                <col style={{ width: '16%' }} />
              </colgroup>
              <thead>
                <tr>
                  <th>Código</th>
                  <th>Estudiante</th>
                  <th>Promedio</th>
                  <th>Estado</th>
                  <th>Asistencia</th>
                  <th>Evaluaciones</th>
                  <th>Justificaciones</th>
                </tr>
              </thead>
              <tbody>
                {filteredDirectory.map((row) => (
                  <tr key={row.id}>
                    <td className="cell-mono">{row.code}</td>
                    <td>
                      <button
                        type="button"
                        className="student-link"
                        onClick={() => setSelectedStudent(row)}
                      >
                        {row.name}
                      </button>
                    </td>
                    <td><strong>{row.average == null ? '—' : row.average}</strong></td>
                    <td>
                      <Badge variant={row.status.variant} size="sm">{row.status.label}</Badge>
                    </td>
                    <td>
                      <strong className={row.attendanceRate != null && row.attendanceRate < 75 ? 'is-warning-text' : 'is-success-text'}>
                        {row.attendanceRate == null ? '—' : `${row.attendanceRate}%`}
                      </strong>
                      <span className="cell-muted"> · {row.attendanceRecords} reg.</span>
                    </td>
                    <td>
                      {row.gradedCount == null ? '—' : `${row.gradedCount}/${evaluations.length}`}
                    </td>
                    <td>
                      <span className="directory-justifications">
                        <span>{row.justificationCount}</span>
                        {row.pendingJustificationCount > 0 && (
                          <Badge variant="warning" size="sm">
                            {row.pendingJustificationCount} pend.
                          </Badge>
                        )}
                      </span>
                    </td>
                  </tr>
                ))}
                {filteredDirectory.length === 0 && (
                  <tr>
                    <td colSpan={7}>
                      <EmptyState
                        compact
                        icon={<Users size={22} />}
                        title={section.students.length === 0 ? 'Sin estudiantes matriculados' : 'Sin coincidencias'}
                        description={section.students.length === 0
                          ? 'La sección todavía no tiene estudiantes matriculados.'
                          : 'Prueba con otro nombre o código de estudiante.'}
                        action={directoryQuery ? (
                          <Button size="sm" variant="ghost" onClick={() => setDirectoryQuery('')}>
                            Limpiar búsqueda
                          </Button>
                        ) : undefined}
                      />
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {tab === 'messages' && (
        <div
          className="glass-panel"
          id="section-panel-messages"
          role="tabpanel"
          aria-labelledby="section-tab-messages"
        >
          <SectionHeader
            compact
            icon={<MessageSquare size={18} />}
            eyebrow="Mensajería"
            title="Mensajes con estudiantes"
            description="Conversaciones directas con los estudiantes de la sección."
            aside={
              <Badge variant="outline" size="sm">
                {section.students.length} {section.students.length === 1 ? 'estudiante' : 'estudiantes'}
              </Badge>
            }
          />
          <MessagesPanel
            conversations={conversations}
            selectedKey={selectedConversationKey}
            onSelect={selectConversation}
            messages={messages}
            currentRole="DOCENTE"
            loadingConversations={conversationsLoading}
            loadingMessages={messagesLoading}
            sending={messageSending}
            onSend={sendMessage}
            onSendAttachment={sendMessageAttachment}
            onBroadcast={broadcastMessage}
            onDownloadAttachment={downloadMessageAttachment}
            sendingAttachment={messageAttachmentSending}
            broadcasting={messageBroadcasting}
          />
        </div>
      )}

      {tab === 'coursework' && (
        <div
          className="glass-panel"
          id="section-panel-coursework"
          role="tabpanel"
          aria-labelledby="section-tab-coursework"
        >
          <SectionHeader
            compact
            icon={<BookOpen size={18} />}
            eyebrow="Trabajo del curso"
            title="Materiales y tareas"
            description="Publica recursos y tareas, y califica las entregas de tus estudiantes."
            aside={
              <>
                <Button size="sm" variant="secondary" leftIcon={<Plus size={14} />} onClick={() => openMaterialModal()}>
                  Nuevo material
                </Button>
                <Button size="sm" leftIcon={<Plus size={14} />} onClick={() => openTaskModal()}>
                  Nueva tarea
                </Button>
              </>
            }
          />

          <div className="coursework">
            <section className="coursework__block" aria-label="Materiales de la sección">
              <div className="coursework__head">
                <h4 className="coursework__title">Materiales</h4>
                <Badge variant="outline" size="sm">{materials.length}</Badge>
              </div>
              {materials.length === 0 ? (
                <p className="coursework__empty">Aún no has publicado materiales para esta sección.</p>
              ) : (
                <ul className="material-list">
                  {materials.map((material) => (
                    <li className="material-card" key={material.id}>
                      <div className="material-card__body">
                        <div className="material-card__meta">
                          <span>{formatPublishedAt(material.publishedAt)}</span>
                        </div>
                        <strong className="material-card__title">{material.title}</strong>
                        {material.description && (
                          <p className="material-card__description">{material.description}</p>
                        )}
                        {material.link && (
                          <a
                            className="material-card__url"
                            href={material.link}
                            target="_blank"
                            rel="noreferrer noopener"
                          >
                            <Link2 size={13} aria-hidden="true" /> {material.link}
                          </a>
                        )}
                        {material.attachmentName && (
                          <Button
                            size="sm"
                            variant="ghost"
                            leftIcon={<Paperclip size={14} />}
                            onClick={() => downloadMaterialFile(material)}
                          >
                            {material.attachmentName}
                          </Button>
                        )}
                      </div>
                      <Button
                        size="sm"
                        variant="ghost"
                        leftIcon={<Pencil size={14} />}
                        onClick={() => openMaterialModal(material)}
                      >
                        Editar
                      </Button>
                      <Button
                        size="sm"
                        variant="ghost"
                        leftIcon={<Trash2 size={14} />}
                        onClick={() => deleteMaterial(material)}
                        isLoading={deletingMaterialId === material.id}
                      >
                        Retirar
                      </Button>
                    </li>
                  ))}
                </ul>
              )}
            </section>

            <section className="coursework__block" aria-label="Tareas de la sección">
              <div className="coursework__head">
                <h4 className="coursework__title">Tareas</h4>
                <Badge variant="outline" size="sm">{tasks.length}</Badge>
              </div>
              {tasks.length === 0 ? (
                <p className="coursework__empty">Aún no has publicado tareas para esta sección.</p>
              ) : (
                <ul className="task-list">
                  {tasks.map((task) => (
                    <li className="task-card" key={task.id}>
                      <div className="task-card__head">
                        <div>
                          <strong className="task-card__title">{task.title}</strong>
                          <span className="task-card__course">Entrega: {formatShortDate(task.dueDate)} · Puntaje: {task.maxScore}</span>
                        </div>
                        <Badge variant={task.submissionCount > 0 ? 'info' : 'outline'} size="sm">
                          {task.submissionCount} {task.submissionCount === 1 ? 'entrega' : 'entregas'}
                        </Badge>
                      </div>
                      <p className="task-card__instructions">{task.instructions}</p>
                      <div className="task-card__actions">
                        <Button
                          size="sm"
                          variant="secondary"
                          leftIcon={<ClipboardList size={14} />}
                          onClick={() => openSubmissions(task)}
                        >
                          Ver entregas
                        </Button>
                        <Button
                          size="sm"
                          variant="ghost"
                          leftIcon={<Pencil size={14} />}
                          onClick={() => openTaskModal(task)}
                        >
                          Editar
                        </Button>
                        <Button
                          size="sm"
                          variant="ghost"
                          leftIcon={<Trash2 size={14} />}
                          onClick={() => deleteTask(task)}
                          isLoading={deletingTaskId === task.id}
                        >
                          Retirar
                        </Button>
                      </div>
                    </li>
                  ))}
                </ul>
              )}
            </section>
          </div>
        </div>
      )}

      {tab === 'feedback' && (
        <div
          className="glass-panel"
          id="section-panel-feedback"
          role="tabpanel"
          aria-labelledby="section-tab-feedback"
        >
          <SectionHeader
            compact
            icon={<Star size={18} />}
            eyebrow="Opinión estudiantil"
            title="Evaluación del docente"
            description="Resultados anónimos de la evaluación realizada por los estudiantes de la sección."
            aside={
              <Badge variant="outline" size="sm">
                {teacherEvaluations.length} {teacherEvaluations.length === 1 ? 'respuesta' : 'respuestas'}
              </Badge>
            }
          />
          <TeacherEvaluationSummary evaluations={teacherEvaluations} />
        </div>
      )}

      {tab === 'announcements' && (
        <div
          className="glass-panel"
          id="section-panel-announcements"
          role="tabpanel"
          aria-labelledby="section-tab-announcements"
        >
          <SectionHeader
            compact
            icon={<Megaphone size={18} />}
            eyebrow="Comunicación"
            title="Comunicados de la sección"
            description="Publica avisos que los estudiantes verán en su bandeja."
            aside={
              <>
                <Badge variant="outline" size="sm">
                  {announcements.length} {announcements.length === 1 ? 'comunicado' : 'comunicados'}
                </Badge>
                <Button size="sm" leftIcon={<Plus size={14} />} onClick={() => openAnnouncementModal()}>
                  Nuevo comunicado
                </Button>
              </>
            }
          />

          {announcements.length === 0 ? (
            <EmptyState
              compact
              icon={<Megaphone size={22} />}
              title="Sin comunicados publicados"
              description="Publica el primer aviso para mantener informados a los estudiantes de la sección."
              action={(
                <Button size="sm" leftIcon={<Plus size={14} />} onClick={() => openAnnouncementModal()}>
                  Nuevo comunicado
                </Button>
              )}
            />
          ) : (
            <ul className="announcement-list">
              {announcements.map((announcement) => (
                <li
                  className={`announcement-card is-${announcement.type.toLowerCase()}`}
                  key={announcement.id}
                >
                  <div className="announcement-card__head">
                    <Badge
                      variant={ANNOUNCEMENT_TYPE_VARIANTS[announcement.type as keyof typeof ANNOUNCEMENT_TYPE_VARIANTS] ?? 'outline'}
                      size="sm"
                    >
                      {ANNOUNCEMENT_TYPE_LABELS[announcement.type] ?? announcement.type}
                    </Badge>
                    <span className="announcement-card__date">
                      {formatPublishedAt(announcement.publishedAt)}
                    </span>
                  </div>
                  <strong className="announcement-card__title">{announcement.title}</strong>
                  <p className="announcement-card__message">{announcement.message}</p>
                  <div className="announcement-card__foot">
                    <span className="announcement-card__author">
                      Publicado por {announcement.publishedBy} · {announcement.readCount}/{announcement.recipients} leídos
                    </span>
                    <Button
                      size="sm"
                      variant="ghost"
                      leftIcon={<Pencil size={14} />}
                      onClick={() => openAnnouncementModal(announcement)}
                    >
                      Editar
                    </Button>
                    <Button
                      size="sm"
                      variant="ghost"
                      leftIcon={<Trash2 size={14} />}
                      onClick={() => deleteAnnouncement(announcement)}
                      isLoading={deletingAnnouncementId === announcement.id}
                    >
                      Retirar
                    </Button>
                  </div>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}

      {tab === 'act' && (
        <div
          className="glass-panel"
          id="section-panel-act"
          role="tabpanel"
          aria-labelledby="section-tab-act"
        >
          <SectionHeader
            compact
            icon={<CheckCircle2 size={18} />}
            eyebrow="Cierre"
            title="Acta de evaluación"
            description="Promedios finales y estado de cierre de la sección."
            aside={
              <>
                <Button
                  size="sm"
                  variant="secondary"
                  onClick={exportActaCsv}
                  disabled={!preview || preview.students.length === 0}
                  leftIcon={<Download size={15} />}
                >
                  CSV
                </Button>
                <Button
                  size="sm"
                  variant="secondary"
                  onClick={exportActaPdf}
                  isLoading={exportingActa}
                  leftIcon={<Download size={15} />}
                >
                  PDF
                </Button>
                <Badge variant={closed ? 'success' : 'warning'} size="sm" dot>{closed ? 'Cerrada' : 'Abierta'}</Badge>
                {closed && (
                  teacherRequests.some((request) => request.type === 'RECTIFICACION_ACTA' && request.status === 'PENDIENTE') ? (
                    <Badge variant="warning" size="sm">Rectificación pendiente</Badge>
                  ) : (
                    <Button
                      size="sm"
                      variant="secondary"
                      onClick={openActRequest}
                      leftIcon={<RotateCcw size={15} />}
                    >
                      Solicitar rectificación
                    </Button>
                  )
                )}
                {!closed && (
                  pendingClosure ? (
                    <Badge variant="warning" size="sm">Cierre pendiente</Badge>
                  ) : (
                    <Button
                      size="sm"
                      variant="danger"
                      onClick={openActClosureRequest}
                      disabled={!canCloseActa}
                      title={!canCloseActa ? 'El peso acumulado debe ser 100% y debe haber evaluaciones.' : undefined}
                    >
                      Solicitar cierre
                    </Button>
                  )
                )}
              </>
            }
          />

          <div className="section-summary-grid">
            <div className="section-summary-card">
              <span>Peso acumulado</span>
              <strong className={totalWeight === 100 ? 'is-success' : 'is-warning'}>{totalWeight}%</strong>
              <small>{evaluations.length} {evaluations.length === 1 ? 'evaluación' : 'evaluaciones'}</small>
            </div>
            <div className="section-summary-card">
              <span>Estudiantes</span>
              <strong>{section.students.length}</strong>
              <small>Matriculados en la sección</small>
            </div>
            <div className="section-summary-card">
              <span>Estado</span>
              <strong>{closed ? 'Cerrada' : 'Abierta'}</strong>
              <small>{closed ? 'Notas definitivas' : 'Pendiente de cierre'}</small>
            </div>
          </div>

          {!closed && evaluations.length === 0 && (
            <p className="section-callout is-warning">
              Agrega evaluaciones antes de cerrar el acta.
            </p>
          )}
          {!closed && evaluations.length > 0 && totalWeight !== 100 && (
            <p className="section-callout is-warning">
              El peso acumulado debe ser 100 % para cerrar el acta. Actualmente es {totalWeight} %.
            </p>
          )}
          {closed && (
            <p className="section-callout is-success">
              Acta cerrada: las notas y la asistencia quedaron bloqueadas.
            </p>
          )}

          {!closed && preview && preview.complete && preview.students.length > 0 && (
            <p className="section-callout is-info">
              Vista previa: el acta está lista para cerrarse. Los promedios se consolidarán al confirmar el cierre.
            </p>
          )}

          {!closed && (
            <div className="acta-validation">
              <div className="acta-validation__head">
                <strong>Validación previa al cierre</strong>
                <Badge variant={incompleteStudents.length === 0 ? 'success' : 'warning'} size="sm">
                  {incompleteStudents.length === 0 ? 'Todo listo' : `${incompleteStudents.length} pendientes`}
                </Badge>
              </div>
              <ul className="acta-check-list">
                <li className={totalWeight === 100 ? 'is-ok' : 'is-warn'}>
                  {totalWeight === 100 ? <CheckCircle2 size={15} aria-hidden="true" /> : <AlertTriangle size={15} aria-hidden="true" />}
                  <span>Peso acumulado: <strong>{totalWeight}%</strong> {totalWeight === 100 ? '· listo para cerrar' : '· debe llegar a 100%'}</span>
                </li>
                <li className={evaluations.length > 0 ? 'is-ok' : 'is-warn'}>
                  {evaluations.length > 0 ? <CheckCircle2 size={15} aria-hidden="true" /> : <AlertTriangle size={15} aria-hidden="true" />}
                  <span>{evaluations.length} {evaluations.length === 1 ? 'evaluación registrada' : 'evaluaciones registradas'}</span>
                </li>
                <li className={incompleteStudents.length === 0 ? 'is-ok' : 'is-warn'}>
                  {incompleteStudents.length === 0 ? <CheckCircle2 size={15} aria-hidden="true" /> : <AlertTriangle size={15} aria-hidden="true" />}
                  <span>
                    {incompleteStudents.length === 0
                      ? 'Todos los estudiantes tienen sus evaluaciones calificadas'
                      : `${incompleteStudents.length} ${incompleteStudents.length === 1 ? 'estudiante tiene' : 'estudiantes tienen'} evaluaciones sin calificar`}
                  </span>
                </li>
              </ul>
              {incompleteStudents.length > 0 && (
                <details className="acta-pending">
                  <summary>Ver estudiantes con evaluaciones pendientes</summary>
                  <ul>
                    {incompleteStudents.map((student) => (
                      <li key={student.studentId}>
                        <span className="cell-mono">{student.studentCode}</span>
                        <span>{student.studentName}</span>
                        <strong>{student.gradedCount}/{evaluations.length}</strong>
                      </li>
                    ))}
                  </ul>
                </details>
              )}
            </div>
          )}

          {closed ? (
            <div className="data-table-wrap" role="region" aria-label="Tabla de datos" tabIndex={0}>
              <table className="data-table data-table--stack">
                <colgroup>
                <col style={{ width: '13%' }} />
                <col style={{ width: '32%' }} />
                <col style={{ width: '15%' }} />
                <col style={{ width: '25%' }} />
                <col style={{ width: '15%' }} />
                </colgroup>
                <thead><tr><th>Código</th><th>Estudiante</th><th>Promedio</th><th>Estado</th><th>Créditos</th></tr></thead>
                <tbody>
                  {(acta?.details ?? []).map((detail) => (
                    <tr key={detail.studentId}>
                      <td className="cell-mono">{detail.studentCode}</td>
                      <td>{detail.studentName}</td>
                      <td>{detail.average}</td>
                      <td><Badge variant={detail.approved ? 'success' : 'danger'} size="sm">{detail.approved ? 'Aprobado' : 'Desaprobado'}</Badge></td>
                      <td>{detail.credits}</td>
                    </tr>
                  ))}
                  {(acta?.details ?? []).length === 0 && (
                    <tr>
                      <td colSpan={5}>
                        <EmptyState
                          compact
                          icon={<ClipboardList size={22} />}
                          title="Sin detalles del acta"
                          description="No hay promedios registrados en el acta."
                        />
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          ) : (
            <div className="data-table-wrap" role="region" aria-label="Tabla de datos" tabIndex={0}>
              <table className="data-table data-table--stack">
                <colgroup>
                <col style={{ width: '13%' }} />
                <col style={{ width: '28%' }} />
                <col style={{ width: '14%' }} />
                <col style={{ width: '15%' }} />
                <col style={{ width: '18%' }} />
                <col style={{ width: '12%' }} />
                </colgroup>
                <thead><tr><th>Código</th><th>Estudiante</th><th>Calificadas</th><th>Promedio</th><th>Estado</th><th>Créditos</th></tr></thead>
                <tbody>
                  {(preview?.students ?? []).map((student) => {
                    const noAverage = student.average == null;
                    const preliminary = !preview?.complete;
                    const variant = noAverage ? 'outline' : preliminary ? 'warning' : student.approved ? 'success' : 'danger';
                    const label = noAverage ? 'Sin notas' : preliminary ? 'Preliminar' : student.approved ? 'Aprobado' : 'Desaprobado';

                    return (
                      <tr key={student.studentId}>
                        <td className="cell-mono">{student.studentCode}</td>
                        <td>{student.studentName}</td>
                        <td>{student.gradedCount}/{evaluations.length}</td>
                        <td>{student.average ?? '—'}</td>
                        <td><Badge variant={variant} size="sm">{label}</Badge></td>
                        <td>{student.credits}</td>
                      </tr>
                    );
                  })}
                  {(preview?.students ?? []).length === 0 && (
                    <tr>
                      <td colSpan={6}>
                        <EmptyState
                          compact
                          icon={<ClipboardList size={22} />}
                          title="Vista previa no disponible"
                          description="Agrega estudiantes y evaluaciones para ver los promedios preliminares."
                        />
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          )}
          {closed && acta?.closedAt && (
            <p style={{ margin: '12px 0 0', fontSize: 'var(--text-sm)', color: 'var(--text-muted)' }}>
              Cerrada el {new Date(acta.closedAt).toLocaleString('es-PE')}.
            </p>
          )}
          {closed && acta && (acta.signatureHash || acta.signedBy) && (
            <div className="section-callout is-info" style={{ marginTop: '12px' }}>
              <div style={{ display: 'grid', gap: '4px' }}>
                <strong>Acta firmada digitalmente</strong>
                <span>
                  Firma: {acta.signedBy ?? '—'}
                  {acta.signedAt ? ` · ${new Date(acta.signedAt).toLocaleString('es-PE')}` : ''}
                </span>
                {acta.signatureHash && (
                  <span style={{ wordBreak: 'break-all', fontSize: 'var(--text-xs)' }}>
                    SHA-256: <code>{acta.signatureHash}</code>
                  </span>
                )}
              </div>
            </div>
          )}

          {teacherRequests.length > 0 && (
            <section className="approval-panel" aria-label="Solicitudes de la sección">
              <div className="approval-panel__head">
                <div>
                  <h4 className="approval-panel__title">Solicitudes de la sección</h4>
                  <p className="approval-panel__subtitle">
                    {requestsLoading
                      ? 'Cargando solicitudes…'
                      : 'Cambios de nota, cierres y rectificaciones enviadas a coordinación.'}
                  </p>
                </div>
                <Badge variant="outline" size="sm">{teacherRequests.length}</Badge>
              </div>
              <ul className="teacher-request-list">
                {teacherRequests.map((request) => (
                  <li className="teacher-request-item" key={request.id}>
                    <div className="teacher-request-item__body">
                      <strong>
                        {request.type === 'CAMBIO_NOTA'
                          ? `Cambio de nota · ${request.evaluationName ?? ''}`
                          : request.type === 'CIERRE_ACTA'
                            ? 'Cierre de acta'
                            : 'Rectificación de acta'}
                      </strong>
                      <span>
                        {request.studentName ? `${request.studentName} · ` : ''}
                        {request.reason}
                      </span>
                      {request.response && (
                        <span className="teacher-request-item__response">
                          Respuesta: {request.response}
                        </span>
                      )}
                    </div>
                    <Badge
                      variant={request.status === 'APROBADA' ? 'success' : request.status === 'RECHAZADA' ? 'danger' : 'warning'}
                      size="sm"
                    >
                      {request.status === 'APROBADA' ? 'Aprobada' : request.status === 'RECHAZADA' ? 'Rechazada' : 'Pendiente'}
                    </Badge>
                  </li>
                ))}
              </ul>
            </section>
          )}
        </div>
      )}

      {selectedStudent && (
        <Modal
          title="Ficha del estudiante"
          subtitle={`${selectedStudent.code} · ${section.courseCode}-${section.sectionCode}`}
          icon={<Users size={20} />}
          placement="right"
          maxWidth="560px"
          onClose={() => setSelectedStudent(null)}
        >
          <div className="student-profile">
            <header className="student-profile__head">
              <span className="student-profile__avatar" aria-hidden="true">
                {selectedStudent.name.slice(0, 1).toUpperCase()}
              </span>
              <div>
                <strong>{selectedStudent.name}</strong>
                <span>{selectedStudent.code}</span>
                <div className="student-profile__contact">
                  <span>{selectedStudent.email || 'Correo no registrado'}</span>
                  <span>{selectedStudent.phone || 'Teléfono no registrado'}</span>
                </div>
              </div>
              <Badge variant={selectedStudent.status.variant} size="sm">
                {selectedStudent.status.label}
              </Badge>
            </header>

            <div className="section-summary-grid">
              <div className="section-summary-card">
                <span>Promedio</span>
                <strong>{selectedStudent.average ?? '—'}</strong>
                <small>Escala 0 a 20</small>
              </div>
              <div className="section-summary-card">
                <span>Asistencia</span>
                <strong className={selectedStudent.attendanceRate != null && selectedStudent.attendanceRate < 75 ? 'is-warning-text' : 'is-success-text'}>
                  {selectedStudent.attendanceRate == null ? '—' : `${selectedStudent.attendanceRate}%`}
                </strong>
                <small>{selectedStudent.attendanceRecords} registros</small>
              </div>
              <div className="section-summary-card">
                <span>Evaluaciones</span>
                <strong>{selectedStudent.gradedCount == null ? '—' : `${selectedStudent.gradedCount}/${evaluations.length}`}</strong>
                <small>Calificadas</small>
              </div>
              <div className="section-summary-card">
                <span>Justificaciones</span>
                <strong>{selectedStudent.justificationCount}</strong>
                <small>{selectedStudent.pendingJustificationCount} pendientes</small>
              </div>
            </div>

            {(selectedStudent.average != null && selectedStudent.average < (preview?.minimumGrade ?? 12))
              || (selectedStudent.attendanceRate != null && selectedStudent.attendanceRate < 75) ? (
                <p className="section-callout is-warning">
                  <AlertTriangle size={15} aria-hidden="true" /> El estudiante requiere seguimiento académico.
                </p>
              ) : (
                <p className="section-callout is-success">
                  <CheckCircle2 size={15} aria-hidden="true" /> Sin alertas académicas relevantes.
                </p>
              )}

            <div className="student-profile__actions">
              <Button
                size="sm"
                leftIcon={<MessageSquare size={14} />}
                onClick={() => openMessagesForStudent(selectedStudent.id)}
              >
                Enviar mensaje
              </Button>
              <Button
                size="sm"
                variant="secondary"
                onClick={() => {
                  setSelectedStudent(null);
                  changeTab('grades');
                }}
              >
                Ver notas
              </Button>
              <Button
                size="sm"
                variant="ghost"
                onClick={() => {
                  setSelectedStudent(null);
                  changeTab('attendance');
                }}
              >
                Ver asistencia
              </Button>
            </div>
          </div>
        </Modal>
      )}

      {gradeChangeTarget && selectedEvaluation && (
        <Modal
          title="Solicitar cambio de nota"
          subtitle={`${selectedEvaluation.name} · ${gradeChangeTarget.studentName ?? ''}`}
          icon={<Pencil size={20} />}
          maxWidth="560px"
          onClose={() => setGradeChangeTarget(null)}
        >
          <form className="modal-form" onSubmit={submitGradeChange}>
            <p className="section-callout is-info" style={{ margin: 0 }}>
              La solicitud será revisada por coordinación antes de modificar el acta.
            </p>
            <div className="field">
              <label className="field-label" htmlFor="grade-change-score">Nueva nota (0–{selectedEvaluation.maxScore})</label>
              <input
                id="grade-change-score"
                style={academicInputStyle}
                type="number"
                min={0}
                max={selectedEvaluation.maxScore}
                step={0.01}
                value={gradeChangeScore}
                onChange={(event) => setGradeChangeScore(event.target.value)}
                required
                data-autofocus
              />
              <span className="field-hint">
                Nota actual: {gradeChangeTarget.score ?? '—'} / {selectedEvaluation.maxScore}
              </span>
            </div>
            <div className="field">
              <label className="field-label" htmlFor="grade-change-reason">Motivo</label>
              <textarea
                id="grade-change-reason"
                style={{ ...academicInputStyle, minHeight: '100px', resize: 'vertical' }}
                value={gradeChangeReason}
                onChange={(event) => setGradeChangeReason(event.target.value)}
                maxLength={1000}
                rows={4}
                placeholder="Explica la corrección solicitada."
                required
              />
              <span className="field-hint">{gradeChangeReason.length}/1000 caracteres</span>
            </div>
            {gradeChangeError && <p className="form-error" role="alert">{gradeChangeError}</p>}
            <div className="modal-form-footer">
              <Button type="button" variant="secondary" onClick={() => setGradeChangeTarget(null)}>
                Cancelar
              </Button>
              <Button type="submit" isLoading={gradeChangeSaving}>
                Enviar solicitud
              </Button>
            </div>
          </form>
        </Modal>
      )}

      {actClosureOpen && (
        <Modal
          title="Solicitar cierre de acta"
          subtitle={`${section.courseCode}-${section.sectionCode} · ${section.periodCode}`}
          icon={<CheckCircle2 size={20} />}
          maxWidth="560px"
          onClose={() => setActClosureOpen(false)}
        >
          <form className="modal-form" onSubmit={submitActClosureRequest}>
            <p className="section-callout is-info" style={{ margin: 0 }}>
              Coordinación revisará y aprobará el cierre. Al aprobarlo, el acta se bloqueará y quedará firmada
              con un hash SHA-256.
            </p>
            <div className="field">
              <label className="field-label" htmlFor="act-closure-reason">Motivo del cierre</label>
              <textarea
                id="act-closure-reason"
                style={{ ...academicInputStyle, minHeight: '110px', resize: 'vertical' }}
                value={actClosureReason}
                onChange={(event) => setActClosureReason(event.target.value)}
                maxLength={1000}
                rows={4}
                placeholder="Indica que las notas fueron consolidadas y el acta está lista para cierre."
                data-autofocus
                required
              />
              <span className="field-hint">{actClosureReason.length}/1000 caracteres</span>
            </div>
            {actClosureError && <p className="form-error" role="alert">{actClosureError}</p>}
            <div className="modal-form-footer">
              <Button type="button" variant="secondary" onClick={() => setActClosureOpen(false)}>
                Cancelar
              </Button>
              <Button type="submit" isLoading={actClosureSaving}>
                Solicitar cierre
              </Button>
            </div>
          </form>
        </Modal>
      )}

      {reviewTarget && (
        <Modal
          title={reviewDecision === 'approve' ? 'Aprobar revisión de nota' : 'Rechazar revisión de nota'}
          subtitle={`${reviewTarget.studentName ?? ''} · ${reviewTarget.evaluationName ?? ''}`}
          icon={<Pencil size={20} />}
          maxWidth="560px"
          isDirty={reviewResponse.trim().length > 0 || reviewScore !== String(reviewTarget.oldScore ?? '')}
          onClose={() => setReviewTarget(null)}
        >
          <form className="modal-form" onSubmit={submitGradeReview}>
            {reviewError && (
              <div className="form-error-banner" role="alert">
                <AlertTriangle size={15} />
                <span>{reviewError}</span>
              </div>
            )}
            <p className="section-callout is-info" style={{ margin: 0 }}>
              {reviewDecision === 'approve'
                ? 'Se enviará una solicitud de cambio de nota a coordinación. La nota no se modificará hasta que sea aprobada.'
                : 'La revisión quedará rechazada y el estudiante verá tu respuesta.'}
            </p>
            <div className="field">
              <label className="field-label" htmlFor="grade-review-reason">Motivo del estudiante</label>
              <textarea
                id="grade-review-reason"
                style={{ ...academicInputStyle, minHeight: '70px', resize: 'vertical' }}
                value={reviewTarget.reason}
                readOnly
                rows={3}
              />
              <span className="field-hint">
                Nota actual: {reviewTarget.oldScore ?? '—'} / {reviewTarget.evaluationId
                  ? evaluations.find((evaluation) => evaluation.id === reviewTarget.evaluationId)?.maxScore ?? 20
                  : 20}
              </span>
            </div>
            {reviewDecision === 'approve' && (
              <div className="field">
                <label className="field-label" htmlFor="grade-review-score">Nueva nota propuesta</label>
                <input
                  id="grade-review-score"
                  style={academicInputStyle}
                  type="number"
                  min={0}
                  max={reviewTarget.evaluationId
                    ? evaluations.find((evaluation) => evaluation.id === reviewTarget.evaluationId)?.maxScore ?? 20
                    : 20}
                  step={0.01}
                  value={reviewScore}
                  onChange={(event) => setReviewScore(event.target.value)}
                  required
                  data-autofocus
                />
              </div>
            )}
            <div className="field">
              <label className="field-label" htmlFor="grade-review-response">
                Respuesta {reviewDecision === 'reject' ? 'para el estudiante' : 'para coordinación'}
              </label>
              <textarea
                id="grade-review-response"
                style={{ ...academicInputStyle, minHeight: '90px', resize: 'vertical' }}
                value={reviewResponse}
                onChange={(event) => setReviewResponse(event.target.value)}
                maxLength={500}
                rows={3}
                placeholder={reviewDecision === 'approve'
                  ? 'Sustenta brevemente la corrección (opcional).'
                  : 'Explica por qué la nota se mantiene.'}
                required={reviewDecision === 'reject'}
              />
              <span className="field-hint">{reviewResponse.length}/500 caracteres</span>
            </div>
            <div className="modal-form-footer">
              <Button type="button" variant="secondary" onClick={() => setReviewTarget(null)}>
                Cancelar
              </Button>
              <Button
                type="submit"
                variant={reviewDecision === 'approve' ? 'primary' : 'danger'}
                isLoading={reviewSaving}
              >
                {reviewDecision === 'approve' ? 'Aprobar y enviar' : 'Rechazar revisión'}
              </Button>
            </div>
          </form>
        </Modal>
      )}

      {actRequestOpen && (
        <Modal
          title="Solicitar rectificación de acta"
          subtitle={`${section.courseCode}-${section.sectionCode} · ${section.periodCode}`}
          icon={<RotateCcw size={20} />}
          maxWidth="560px"
          onClose={() => setActRequestOpen(false)}
        >
          <form className="modal-form" onSubmit={submitActRequest}>
            <p className="section-callout is-info" style={{ margin: 0 }}>
              Coordinación revisará la solicitud antes de habilitar la reapertura del acta.
            </p>
            <div className="field">
              <label className="field-label" htmlFor="act-request-reason">Motivo de la rectificación</label>
              <textarea
                id="act-request-reason"
                style={{ ...academicInputStyle, minHeight: '110px', resize: 'vertical' }}
                value={actRequestReason}
                onChange={(event) => setActRequestReason(event.target.value)}
                maxLength={1000}
                rows={4}
                placeholder="Describe la corrección o el motivo académico."
                data-autofocus
                required
              />
              <span className="field-hint">{actRequestReason.length}/1000 caracteres</span>
            </div>
            {actRequestError && <p className="form-error" role="alert">{actRequestError}</p>}
            <div className="modal-form-footer">
              <Button type="button" variant="secondary" onClick={() => setActRequestOpen(false)}>
                Cancelar
              </Button>
              <Button type="submit" isLoading={actRequestSaving}>
                Enviar solicitud
              </Button>
            </div>
          </form>
        </Modal>
      )}

      {historyOpen && (
        <Modal
          title="Historial de la sección"
          subtitle={`${section.courseCode}-${section.sectionCode} · Notas y actas`}
          icon={<History size={20} />}
          maxWidth="720px"
          onClose={() => setHistoryOpen(false)}
        >
          {historyLoading ? (
            <LoadingSpinner message="Cargando historial..." />
          ) : historyEntries.length === 0 ? (
            <EmptyState
              compact
              icon={<History size={22} />}
              title="Sin cambios registrados"
              description="Las modificaciones de notas y actas aparecerán aquí."
            />
          ) : (
            <ul className="section-history" tabIndex={0} aria-label="Cambios registrados en la sección">
              {historyEntries.map((entry) => (
                <li className="section-history__item" key={entry.id}>
                  <span className={`section-history__dot is-${(entry.module ?? '').toLowerCase()}`} aria-hidden="true" />
                  <div className="section-history__body">
                    <strong>{entry.description}</strong>
                    <span>
                      {entry.username} · {new Date(entry.timestamp).toLocaleString('es-PE', {
                        dateStyle: 'medium',
                        timeStyle: 'short',
                      })}
                    </span>
                  </div>
                  <Badge
                    variant={entry.action === 'DELETE' ? 'danger' : entry.action === 'CREATE' ? 'success' : 'info'}
                    size="sm"
                  >
                    {entry.action === 'DELETE' ? 'Eliminación' : entry.action === 'CREATE' ? 'Creación' : 'Cambio'}
                  </Badge>
                </li>
              ))}
            </ul>
          )}
        </Modal>
      )}

      {materialModalOpen && (
        <Modal
          title={editingMaterial ? 'Editar material' : 'Nuevo material'}
          subtitle={`${section.courseCode}-${section.sectionCode} · ${section.periodCode}`}
          icon={<BookOpen size={20} />}
          maxWidth="600px"
          onClose={() => setMaterialModalOpen(false)}
        >
          <form className="modal-form" onSubmit={saveMaterial}>
            <div className="field">
              <label className="field-label" htmlFor="material-title">Título</label>
              <input
                id="material-title"
                style={academicInputStyle}
                value={materialForm.title}
                onChange={(event) => setMaterialForm((current) => ({ ...current, title: event.target.value }))}
                maxLength={150}
                placeholder="Ej. Diapositivas de la semana 5"
                data-autofocus
                required
              />
            </div>
            <div className="field">
              <label className="field-label" htmlFor="material-description">Descripción</label>
              <textarea
                id="material-description"
                style={{ ...academicInputStyle, minHeight: '90px', resize: 'vertical' }}
                value={materialForm.description}
                onChange={(event) => setMaterialForm((current) => ({ ...current, description: event.target.value }))}
                maxLength={1000}
                rows={3}
                placeholder="Indica el contenido o para qué sirve el material."
              />
            </div>
            <div className="field">
              <label className="field-label" htmlFor="material-link">Enlace (opcional)</label>
              <input
                id="material-link"
                style={academicInputStyle}
                type="url"
                value={materialForm.link}
                onChange={(event) => setMaterialForm((current) => ({ ...current, link: event.target.value }))}
                maxLength={500}
                placeholder="https://drive.google.com/..."
              />
              <span className="field-hint">Puedes enlazar Drive, OneDrive, YouTube o cualquier recurso web.</span>
            </div>
            <div className="field">
              <label className="field-label" htmlFor="material-file">Archivo adjunto (opcional)</label>
              {editingMaterial ? (
                <span className="field-hint">
                  {editingMaterial.attachmentName
                    ? `Se conserva el archivo actual: ${editingMaterial.attachmentName}.`
                    : 'Para reemplazar un archivo, retira el material y publica uno nuevo.'}
                </span>
              ) : (
                <>
                  <input
                    id="material-file"
                    type="file"
                    className="file-input"
                    accept=".pdf,.png,.jpg,.jpeg,.doc,.docx,.xls,.xlsx,.ppt,.pptx,.txt,.csv,.zip"
                    onChange={(event) => {
                      setMaterialFile(event.target.files?.[0] ?? null);
                      event.target.value = '';
                    }}
                  />
                  <span className="field-hint">
                    {materialFile ? materialFile.name : 'PDF, Office, imagen o ZIP. Máximo 10 MB.'}
                  </span>
                </>
              )}
            </div>

            {materialError && <p className="form-error" role="alert">{materialError}</p>}

            <div className="modal-form-footer">
              <Button type="button" variant="secondary" onClick={() => setMaterialModalOpen(false)}>
                Cancelar
              </Button>
              <Button type="submit" isLoading={materialSaving}>
                {editingMaterial ? 'Guardar cambios' : 'Publicar material'}
              </Button>
            </div>
          </form>
        </Modal>
      )}

      {taskModalOpen && (
        <Modal
          title={editingTask ? 'Editar tarea' : 'Nueva tarea'}
          subtitle={`${section.courseCode}-${section.sectionCode} · ${section.periodCode}`}
          icon={<ClipboardList size={20} />}
          maxWidth="600px"
          onClose={() => setTaskModalOpen(false)}
        >
          <form className="modal-form" onSubmit={saveTask}>
            <div className="field">
              <label className="field-label" htmlFor="task-title">Título</label>
              <input
                id="task-title"
                style={academicInputStyle}
                value={taskForm.title}
                onChange={(event) => setTaskForm((current) => ({ ...current, title: event.target.value }))}
                maxLength={150}
                placeholder="Ej. Práctica calificada 2"
                data-autofocus
                required
              />
            </div>
            <div className="field">
              <label className="field-label" htmlFor="task-instructions">Instrucciones</label>
              <textarea
                id="task-instructions"
                style={{ ...academicInputStyle, minHeight: '110px', resize: 'vertical' }}
                value={taskForm.instructions}
                onChange={(event) => setTaskForm((current) => ({ ...current, instructions: event.target.value }))}
                maxLength={1500}
                rows={4}
                placeholder="Describe el trabajo, los criterios y el formato de entrega."
                required
              />
              <span className="field-hint">{taskForm.instructions.length}/1500 caracteres</span>
            </div>
            <div className="modal-field-grid">
              <div className="field">
                <label className="field-label">Fecha límite</label>
                <DatePicker
                  style={academicInputStyle}
                  ariaLabel="Fecha límite de la tarea"
                  value={taskForm.dueDate}
                  onChange={(value) => setTaskForm((current) => ({ ...current, dueDate: value }))}
                />
              </div>
              <div className="field">
                <label className="field-label" htmlFor="task-max-score">Puntaje máximo</label>
                <input
                  id="task-max-score"
                  style={academicInputStyle}
                  type="number"
                  min={0.01}
                  max={20}
                  step={0.01}
                  value={taskForm.maxScore}
                  onChange={(event) => setTaskForm((current) => ({ ...current, maxScore: event.target.value }))}
                  required
                />
              </div>
            </div>

            {taskError && <p className="form-error" role="alert">{taskError}</p>}

            <div className="modal-form-footer">
              <Button type="button" variant="secondary" onClick={() => setTaskModalOpen(false)}>
                Cancelar
              </Button>
              <Button type="submit" isLoading={taskSaving}>
                {editingTask ? 'Guardar cambios' : 'Publicar tarea'}
              </Button>
            </div>
          </form>
        </Modal>
      )}

      {submissionsTask && !gradingSubmission && (
        <Modal
          title={`Entregas · ${submissionsTask.title}`}
          subtitle={`${submissionsTask.courseCode}-${submissionsTask.sectionCode} · ${submissions.length} ${submissions.length === 1 ? 'entrega' : 'entregas'}`}
          icon={<ClipboardList size={20} />}
          maxWidth="780px"
          onClose={() => setSubmissionsTask(null)}
        >
          {submissionsLoading ? (
            <LoadingSpinner message="Cargando entregas..." />
          ) : submissions.length === 0 ? (
            <EmptyState
              compact
              icon={<ClipboardList size={22} />}
              title="Sin entregas todavía"
              description="Los estudiantes aún no han registrado entregas para esta tarea."
            />
          ) : (
            <ul className="submission-list">
              {submissions.map((submission) => (
                <li className="submission-card" key={submission.id}>
                  <div className="submission-card__head">
                    <div>
                      <strong>{submission.studentName}</strong>
                      <span className="cell-mono"> · {submission.studentCode}</span>
                    </div>
                    <div className="submission-card__badges">
                      {submission.late && <Badge variant="danger" size="sm">Fuera de plazo</Badge>}
                      {submission.score != null ? (
                        <Badge variant="success" size="sm">{submission.score} / {submissionsTask.maxScore}</Badge>
                      ) : (
                        <Badge variant="warning" size="sm">Por calificar</Badge>
                      )}
                    </div>
                  </div>
                  <p className="submission-card__meta">
                    Enviada: {new Date(submission.submittedAt).toLocaleString('es-PE', {
                      dateStyle: 'medium',
                      timeStyle: 'short',
                    })}
                  </p>
                  {submission.content && <p className="submission-card__content">{submission.content}</p>}
                  {submission.link && (
                    <a
                      className="material-card__url"
                      href={submission.link}
                      target="_blank"
                      rel="noreferrer noopener"
                    >
                      <Link2 size={13} aria-hidden="true" /> {submission.link}
                    </a>
                  )}
                  {submission.attachmentName && (
                    <Button
                      size="sm"
                      variant="ghost"
                      leftIcon={<Paperclip size={14} />}
                      onClick={() => downloadSubmissionFile(submission)}
                    >
                      {submission.attachmentName}
                    </Button>
                  )}
                  {submission.feedback && (
                    <p className="submission-card__content"><strong>Retroalimentación:</strong> {submission.feedback}</p>
                  )}
                  <div className="submission-card__actions">
                    <Button size="sm" variant="secondary" onClick={() => openGrade(submission)}>
                      {submission.score != null ? 'Editar nota' : 'Calificar entrega'}
                    </Button>
                  </div>
                </li>
              ))}
            </ul>
          )}
        </Modal>
      )}

      {gradingSubmission && (
        <Modal
          title="Calificar entrega"
          subtitle={`${gradingSubmission.studentName} · ${gradingSubmission.taskTitle ?? submissionsTask?.title ?? ''}`}
          icon={<CheckCircle2 size={20} />}
          maxWidth="560px"
          onClose={() => setGradingSubmission(null)}
        >
          <form className="modal-form" onSubmit={saveGrade}>
            <div className="field">
              <label className="field-label" htmlFor="submission-score">Nota</label>
              <input
                id="submission-score"
                style={academicInputStyle}
                type="number"
                min={0}
                max={gradingSubmission.taskMaxScore ?? 20}
                step={0.01}
                value={gradeForm.score}
                onChange={(event) => setGradeForm((current) => ({ ...current, score: event.target.value }))}
                data-autofocus
                required
              />
              <span className="field-hint">Puntaje máximo: {gradingSubmission.taskMaxScore ?? 20}</span>
            </div>
            <div className="field">
              <label className="field-label" htmlFor="submission-feedback">Retroalimentación</label>
              <textarea
                id="submission-feedback"
                style={{ ...academicInputStyle, minHeight: '90px', resize: 'vertical' }}
                value={gradeForm.feedback}
                onChange={(event) => setGradeForm((current) => ({ ...current, feedback: event.target.value }))}
                maxLength={1000}
                rows={3}
                placeholder="Comentario para el estudiante."
              />
              <span className="field-hint">{gradeForm.feedback.length}/1000 caracteres</span>
            </div>

            {gradeError && <p className="form-error" role="alert">{gradeError}</p>}

            <div className="modal-form-footer">
              <Button type="button" variant="secondary" onClick={() => setGradingSubmission(null)}>
                Cancelar
              </Button>
              <Button type="submit" isLoading={gradeSaving}>
                Guardar calificación
              </Button>
            </div>
          </form>
        </Modal>
      )}

      {importModalOpen && selectedEvaluation && (
        <Modal
          title="Importar notas desde CSV"
          subtitle={`${selectedEvaluation.name} · ${section.courseCode}-${section.sectionCode}`}
          icon={<Upload size={20} />}
          maxWidth="640px"
          onClose={() => setImportModalOpen(false)}
        >
          <form className="modal-form" onSubmit={applyImportedGrades}>
            <div className="field">
              <label className="field-label" htmlFor="grades-csv-file">Archivo CSV</label>
              <input
                id="grades-csv-file"
                type="file"
                accept=".csv,text/csv"
                className="file-input"
                onChange={async (event) => {
                  const file = event.target.files?.[0];
                  if (!file) return;
                  setImportText(await file.text());
                  setImportErrors([]);
                  setImportSummary(null);
                  setImportPreview([]);
                  event.target.value = '';
                }}
              />
              <span className="field-hint">
                Columnas: Código, Estudiante, Nota, Observación. También se acepta Código, Nota, Observación.
              </span>
            </div>

            <div className="field">
              <label className="field-label" htmlFor="grades-csv-text">Contenido CSV</label>
              <textarea
                id="grades-csv-text"
                style={{ ...academicInputStyle, minHeight: '170px', resize: 'vertical', fontFamily: 'var(--font-mono)' }}
                value={importText}
                onChange={(event) => {
                  setImportText(event.target.value);
                  setImportPreview([]);
                  setImportErrors([]);
                  setImportSummary(null);
                }}
                placeholder={'Código,Estudiante,Nota,Observación\n2023-010482,Lucía Vega,16.5,Buen desempeño'}
                rows={7}
                spellCheck={false}
              />
            </div>

            {importSummary && <p className="import-summary">{importSummary}</p>}
            {importErrors.length > 0 && (
              <div role="alert">
                <ul className="import-errors">
                  {importErrors.map((error) => <li key={error}>{error}</li>)}
                </ul>
              </div>
            )}

            {importPreview.length > 0 && (
              <div
                className="import-preview"
                role="region"
                aria-label="Previsualización de notas importadas"
              >
                <div className="import-preview__head">
                  <strong>Previsualización</strong>
                  <span>{importPreview.length} {importPreview.length === 1 ? 'fila' : 'filas'} válidas</span>
                </div>
                <div className="data-table-wrap" role="region" aria-label="Tabla de datos" tabIndex={0}>
                  <table className="data-table import-preview__table">
                    <thead>
                      <tr>
                        <th>Código</th>
                        <th>Estudiante</th>
                        <th>Actual</th>
                        <th>Nueva</th>
                        <th>Cambio</th>
                      </tr>
                    </thead>
                    <tbody>
                      {importPreview.map((row) => (
                        <tr key={row.studentId}>
                          <td className="cell-mono">{row.studentCode}</td>
                          <td>{row.studentName}</td>
                          <td>{row.previousScore ?? '—'}</td>
                          <td><strong>{row.score}</strong></td>
                          <td>
                            <Badge
                              size="sm"
                              variant={row.previousScore == null
                                ? 'info'
                                : row.score > row.previousScore
                                  ? 'success'
                                  : row.score < row.previousScore
                                    ? 'warning'
                                    : 'outline'}
                            >
                              {row.previousScore == null
                                ? 'Nueva'
                                : row.score > row.previousScore
                                  ? 'Sube'
                                  : row.score < row.previousScore
                                    ? 'Baja'
                                    : 'Igual'}
                            </Badge>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>
            )}

            <div className="modal-form-footer">
              <Button
                type="button"
                variant="ghost"
                leftIcon={<FileDown size={14} />}
                onClick={downloadGradesTemplate}
              >
                Descargar plantilla
              </Button>
              <Button
                type="button"
                variant="secondary"
                onClick={buildImportPreview}
                disabled={!importText.trim() || importSaving}
              >
                Previsualizar
              </Button>
              <Button
                type="button"
                variant="secondary"
                onClick={() => setImportModalOpen(false)}
              >
                Cerrar
              </Button>
              <Button
                type="submit"
                isLoading={importSaving}
                disabled={!importText.trim() || importPreview.length === 0}
              >
                {importPreview.length > 0
                  ? `Aplicar ${importPreview.length} ${importPreview.length === 1 ? 'nota' : 'notas'}`
                  : 'Aplicar notas'}
              </Button>
            </div>
          </form>
        </Modal>
      )}

      {evaluationModalOpen && (
        <Modal
          title={editingEvaluationId ? 'Editar evaluación' : 'Nueva evaluación'}
          subtitle={`${section.courseCode}-${section.sectionCode} · ${section.periodCode}`}
          icon={<Pencil size={20} />}
          maxWidth="560px"
          onClose={() => setEvaluationModalOpen(false)}
        >
          <form className="modal-form" onSubmit={saveEvaluation}>
            <div className="modal-field-grid">
              <div className="field">
                <label className="field-label" htmlFor="section-evaluation-name">Nombre</label>
                <input
                  id="section-evaluation-name"
                  style={academicInputStyle}
                  value={evaluationForm.name}
                  onChange={(event) => setEvaluationForm((current) => ({ ...current, name: event.target.value }))}
                  placeholder="Ej. Examen parcial"
                  required
                />
              </div>
              <div className="field">
                <label className="field-label" htmlFor="section-evaluation-type">Tipo</label>
                <Select
                  id="section-evaluation-type"
                  style={academicInputStyle}
                  value={evaluationForm.type}
                  onChange={(event) => setEvaluationForm((current) => ({ ...current, type: event.target.value }))}
                >
                  <option value="PRACTICA">Práctica</option>
                  <option value="PARCIAL">Parcial</option>
                  <option value="FINAL">Final</option>
                  <option value="OTRO">Otro</option>
                </Select>
              </div>
              <div className="field">
                <label className="field-label" htmlFor="section-evaluation-weight">Peso (%)</label>
                <input
                  id="section-evaluation-weight"
                  style={academicInputStyle}
                  type="number"
                  min={0}
                  max={100}
                  step={0.01}
                  value={evaluationForm.weight}
                  onChange={(event) => setEvaluationForm((current) => ({ ...current, weight: event.target.value }))}
                  required
                />
              </div>
              <div className="field">
                <label className="field-label" htmlFor="section-evaluation-max">Nota máxima</label>
                <input
                  id="section-evaluation-max"
                  style={academicInputStyle}
                  type="number"
                  min={0.01}
                  max={20}
                  step={0.01}
                  value={evaluationForm.maxScore}
                  onChange={(event) => setEvaluationForm((current) => ({ ...current, maxScore: event.target.value }))}
                  required
                />
              </div>
              <div className="field">
                <label className="field-label">Fecha</label>
                <DatePicker
                  style={academicInputStyle}
                  ariaLabel="Fecha de la evaluación"
                  value={evaluationForm.date}
                  onChange={(value) => setEvaluationForm((current) => ({ ...current, date: value }))}
                />
              </div>
            </div>

            {evaluationError && <p className="form-error" role="alert">{evaluationError}</p>}

            <div className="modal-form-footer">
              <Button type="button" variant="secondary" onClick={() => setEvaluationModalOpen(false)}>
                Cancelar
              </Button>
              <Button type="submit" isLoading={evaluationSaving}>
                Guardar evaluación
              </Button>
            </div>
          </form>
        </Modal>
      )}

      {rubricModalOpen && selectedEvaluation && (
        <Modal
          title="Rúbrica de la evaluación"
          subtitle={`${selectedEvaluation.name} · ${selectedEvaluation.weight}% del curso`}
          icon={<Star size={20} />}
          maxWidth="780px"
          onClose={() => setRubricModalOpen(false)}
        >
          <form className="modal-form" onSubmit={saveRubricDefinition}>
            <div className="section-summary-grid">
              <div className="section-summary-card">
                <span>Criterios</span>
                <strong>{rubricForm.length}</strong>
                <small>Componentes de la rúbrica</small>
              </div>
              <div className="section-summary-card">
                <span>Peso acumulado</span>
                <strong className={Math.abs(rubricFormTotal - 100) <= 0.001 ? 'is-success-text' : 'is-warning-text'}>
                  {Math.round(rubricFormTotal * 100) / 100}%
                </strong>
                <small>Debe sumar exactamente 100%</small>
              </div>
              <div className="section-summary-card">
                <span>Estado</span>
                <strong>{closed ? 'Solo lectura' : 'Editable'}</strong>
                <small>{closed ? 'Acta cerrada' : 'Acta abierta'}</small>
              </div>
            </div>

            <p className="section-callout">
              Cada criterio se puntúa de 0 a 20. La nota final se calcula de forma ponderada según el peso
              de cada criterio y la nota máxima de la evaluación.
            </p>

            {rubricForm.map((row, index) => (
              <div
                key={row.key}
                className="field"
                style={{
                  paddingTop: index === 0 ? 0 : '12px',
                  borderTop: index === 0 ? undefined : '1px solid var(--border-light)',
                }}
              >
                <div className="modal-field-grid">
                  <div className="field">
                    <label className="field-label" htmlFor={`rubric-name-${row.key}`}>
                      Criterio {index + 1}
                    </label>
                    <input
                      id={`rubric-name-${row.key}`}
                      style={academicInputStyle}
                      value={row.name}
                      maxLength={150}
                      disabled={closed}
                      onChange={(event) => updateRubricRow(row.key, { name: event.target.value })}
                      placeholder="Ej. Análisis del caso"
                      required
                    />
                  </div>
                  <div className="field">
                    <label className="field-label" htmlFor={`rubric-competency-${row.key}`}>Competencia</label>
                    <input
                      id={`rubric-competency-${row.key}`}
                      style={academicInputStyle}
                      value={row.competency}
                      maxLength={150}
                      disabled={closed}
                      onChange={(event) => updateRubricRow(row.key, { competency: event.target.value })}
                      placeholder="Ej. Pensamiento crítico"
                    />
                  </div>
                  <div className="field">
                    <label className="field-label" htmlFor={`rubric-weight-${row.key}`}>Peso (%)</label>
                    <input
                      id={`rubric-weight-${row.key}`}
                      style={academicInputStyle}
                      type="number"
                      min={0}
                      max={100}
                      step={0.01}
                      value={row.weight}
                      disabled={closed}
                      onChange={(event) => updateRubricRow(row.key, { weight: event.target.value })}
                      required
                    />
                  </div>
                </div>
                <div className="field">
                  <label className="field-label" htmlFor={`rubric-description-${row.key}`}>Descripción</label>
                  <input
                    id={`rubric-description-${row.key}`}
                    style={academicInputStyle}
                    value={row.description}
                    maxLength={500}
                    disabled={closed}
                    onChange={(event) => updateRubricRow(row.key, { description: event.target.value })}
                    placeholder="Describe qué se evalúa en este criterio"
                  />
                </div>
                {!closed && rubricForm.length > 1 && (
                  <Button
                    type="button"
                    size="sm"
                    variant="ghost"
                    leftIcon={<Trash2 size={14} />}
                    onClick={() => removeRubricRow(row.key)}
                  >
                    Quitar criterio
                  </Button>
                )}
              </div>
            ))}

            {!closed && (
              <Button
                type="button"
                size="sm"
                variant="secondary"
                leftIcon={<Plus size={14} />}
                onClick={addRubricRow}
              >
                Agregar criterio
              </Button>
            )}

            {rubricError && <p className="form-error" role="alert">{rubricError}</p>}

            <div className="modal-form-footer">
              <Button type="button" variant="secondary" onClick={() => setRubricModalOpen(false)}>
                {closed ? 'Cerrar' : 'Cancelar'}
              </Button>
              {!closed && (
                <Button
                  type="submit"
                  isLoading={rubricSaving}
                  disabled={Math.abs(rubricFormTotal - 100) > 0.001}
                >
                  Guardar rúbrica
                </Button>
              )}
            </div>
          </form>
        </Modal>
      )}

      {studentRubricTarget && selectedEvaluation && (
        <Modal
          title="Rúbrica del estudiante"
          subtitle={`${studentRubricTarget.studentName ?? ''} · ${selectedEvaluation.name}`}
          icon={<Star size={20} />}
          maxWidth="820px"
          onClose={() => {
            setStudentRubricTarget(null);
            setStudentRubric(null);
            setStudentRubricError(null);
          }}
        >
          {studentRubricLoading ? (
            <LoadingSpinner message="Cargando rúbrica..." />
          ) : studentRubricError && !studentRubric ? (
            <p className="form-error" role="alert">{studentRubricError}</p>
          ) : studentRubric ? (
            <form className="modal-form" onSubmit={saveStudentRubricNote}>
              {studentRubric.criteria.length === 0 ? (
                <EmptyState
                  compact
                  icon={<Star size={22} />}
                  title="Sin criterios de rúbrica"
                  description="Cierra esta ventana y configura la rúbrica de la evaluación antes de puntuar."
                />
              ) : (
                <>
                  <div className="data-table-wrap" role="region" aria-label="Tabla de datos" tabIndex={0}>
                    <table className="data-table">
                      <thead>
                        <tr>
                          <th>Criterio</th>
                          <th>Competencia</th>
                          <th>Peso</th>
                          <th>Puntaje (0–20)</th>
                        </tr>
                      </thead>
                      <tbody>
                        {studentRubric.criteria.map((criterion) => (
                          <tr key={criterion.criterionId}>
                            <td>
                              <strong>{criterion.name}</strong>
                              {criterion.description && (
                                <div className="cell-muted">{criterion.description}</div>
                              )}
                            </td>
                            <td>{criterion.competency || 'Sin competencia'}</td>
                            <td>{criterion.weight}%</td>
                            <td style={{ maxWidth: '130px' }}>
                              <input
                                style={academicInputStyle}
                                type="number"
                                min={0}
                                max={20}
                                step={0.01}
                                aria-label={`Puntaje de ${criterion.name}`}
                                value={studentRubricScores[String(criterion.criterionId)] ?? ''}
                                onChange={(event) => setStudentRubricScores((current) => ({
                                  ...current,
                                  [String(criterion.criterionId)]: event.target.value,
                                }))}
                              />
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>

                  <div className="field">
                    <label className="field-label" htmlFor="student-rubric-observation">
                      Observación (opcional)
                    </label>
                    <input
                      id="student-rubric-observation"
                      style={academicInputStyle}
                      value={studentRubricObservation}
                      maxLength={255}
                      onChange={(event) => setStudentRubricObservation(event.target.value)}
                      placeholder="Comentario para la evaluación"
                    />
                  </div>

                  <div className="section-summary-grid">
                    <div className="section-summary-card">
                      <span>Nota final calculada</span>
                      <strong>{liveStudentFinal == null ? '—' : liveStudentFinal}</strong>
                      <small>de {selectedEvaluation.maxScore ?? 20} puntos</small>
                    </div>
                    <div className="section-summary-card">
                      <span>Criterios puntuados</span>
                      <strong>
                        {studentRubric.criteria.filter((criterion) => {
                          const raw = studentRubricScores[String(criterion.criterionId)];
                          return raw != null && raw !== '' && Number.isFinite(Number(raw));
                        }).length}/{studentRubric.criteria.length}
                      </strong>
                      <small>Para calcular la nota deben estar todos</small>
                    </div>
                  </div>

                  {liveStudentCompetencies.length > 0 && (
                    <>
                      <div className="course-detail__head">
                        <div>
                          <h4 className="course-detail__title">Resumen por competencia</h4>
                          <p className="course-detail__subtitle">
                            Promedio ponderado de los criterios (escala 0-20).
                          </p>
                        </div>
                      </div>
                      <div className="section-summary-grid">
                        {liveStudentCompetencies.map((competency) => (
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
              )}

              {studentRubricError && <p className="form-error" role="alert">{studentRubricError}</p>}

              <div className="modal-form-footer">
                <Button
                  type="button"
                  variant="secondary"
                  onClick={() => {
                    setStudentRubricTarget(null);
                    setStudentRubric(null);
                    setStudentRubricError(null);
                  }}
                >
                  Cancelar
                </Button>
                {studentRubric.criteria.length > 0 && (
                  <Button type="submit" isLoading={studentRubricSaving}>
                    Guardar y calcular nota
                  </Button>
                )}
              </div>
            </form>
          ) : null}
        </Modal>
      )}

      {resolvingJustification && (
        <Modal
          title={resolutionStatus === 'APROBADA' ? 'Aprobar justificación' : 'Rechazar justificación'}
          subtitle={`${resolvingJustification.studentName} · ${formatShortDate(resolvingJustification.date)}`}
          icon={<UserCheck size={20} />}
          maxWidth="520px"
          onClose={() => setResolvingJustification(null)}
        >
          <form className="modal-form" onSubmit={submitResolution}>
            <p className="approval-card__reason" style={{ margin: 0 }}>
              {resolvingJustification.reason}
            </p>

            <div className="field">
              <label className="field-label" htmlFor="justification-resolution">
                Respuesta para el estudiante (opcional)
              </label>
              <textarea
                id="justification-resolution"
                style={{ ...academicInputStyle, minHeight: '96px', resize: 'vertical' }}
                value={resolutionResponse}
                onChange={(event) => setResolutionResponse(event.target.value)}
                maxLength={500}
                rows={3}
                placeholder={resolutionStatus === 'APROBADA'
                  ? 'Indica la validación de la justificación.'
                  : 'Explica brevemente el motivo del rechazo.'}
                data-autofocus
              />
              <span className="field-hint">{resolutionResponse.length}/500 caracteres</span>
            </div>

            {resolutionStatus === 'APROBADA' && (
              <p className="section-callout">
                Al aprobar, la asistencia del estudiante cambiará a <strong>Justificado</strong>.
              </p>
            )}

            {resolutionError && <p className="form-error" role="alert">{resolutionError}</p>}

            <div className="modal-form-footer">
              <Button type="button" variant="secondary" onClick={() => setResolvingJustification(null)}>
                Cancelar
              </Button>
              <Button
                type="submit"
                variant={resolutionStatus === 'APROBADA' ? 'primary' : 'danger'}
                isLoading={resolutionSaving}
              >
                {resolutionStatus === 'APROBADA' ? 'Aprobar' : 'Rechazar'}
              </Button>
            </div>
          </form>
        </Modal>
      )}

      {announcementModalOpen && (
        <Modal
          title={editingAnnouncement ? 'Editar comunicado' : 'Nuevo comunicado'}
          subtitle={`${section.courseCode}-${section.sectionCode} · ${section.periodCode}`}
          icon={<Megaphone size={20} />}
          maxWidth="600px"
          onClose={() => setAnnouncementModalOpen(false)}
        >
          <form className="modal-form" onSubmit={saveAnnouncement}>
            <div className="field">
              <label className="field-label" htmlFor="announcement-title">Título</label>
              <input
                id="announcement-title"
                style={academicInputStyle}
                value={announcementForm.title}
                onChange={(event) => setAnnouncementForm((current) => ({ ...current, title: event.target.value }))}
                maxLength={150}
                placeholder="Ej. Reprogramación del examen parcial"
                data-autofocus
                required
              />
              <span className="field-hint">{announcementForm.title.length}/150 caracteres</span>
            </div>

            <div className="field">
              <label className="field-label" htmlFor="announcement-type">Tipo</label>
              <Select
                id="announcement-type"
                style={academicInputStyle}
                value={announcementForm.type}
                onChange={(event) => setAnnouncementForm((current) => ({ ...current, type: event.target.value }))}
              >
                <option value="INFO">Informativo</option>
                <option value="AVISO">Aviso</option>
                <option value="URGENTE">Urgente</option>
              </Select>
            </div>

            <div className="field">
              <label className="field-label" htmlFor="announcement-message">Mensaje</label>
              <textarea
                id="announcement-message"
                style={{ ...academicInputStyle, minHeight: '130px', resize: 'vertical' }}
                value={announcementForm.message}
                onChange={(event) => setAnnouncementForm((current) => ({ ...current, message: event.target.value }))}
                maxLength={1000}
                rows={5}
                placeholder="Escribe el detalle del comunicado para los estudiantes."
                required
              />
              <span className="field-hint">{announcementForm.message.length}/1000 caracteres</span>
            </div>

            {announcementError && <p className="form-error" role="alert">{announcementError}</p>}

            <div className="modal-form-footer">
              <Button type="button" variant="secondary" onClick={() => setAnnouncementModalOpen(false)}>
                Cancelar
              </Button>
              <Button type="submit" isLoading={announcementSaving}>
                {editingAnnouncement ? 'Guardar cambios' : 'Publicar comunicado'}
              </Button>
            </div>
          </form>
        </Modal>
      )}

      <TeacherCommandPalette
        open={paletteOpen}
        onClose={() => setPaletteOpen(false)}
        items={paletteItems}
        onSelect={handlePaletteSelect}
        placeholder="Buscar pestaña, estudiante o acción..."
        emptyTitle="Sin resultados"
        emptyDescription="Prueba con otra pestaña, estudiante o acción."
      />
    </div>
  );
};
