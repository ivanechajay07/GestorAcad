import React, { useMemo, useState } from 'react';
import {
  CreditCard,
  Download,
  FileText,
  Inbox,
  Plus,
  Star,
  XCircle,
} from 'lucide-react';
import { Badge } from '../ui/Badge';
import { Button } from '../ui/Button';
import { EmptyState } from '../ui/EmptyState';
import { Modal } from '../ui/Modal';
import { Select } from '../ui/Select';
import { academicInputStyle } from '../academic/AcademicUi';
import { TeacherEvaluationPanel } from './TeacherEvaluationPanel';
import { StudentPaymentsPanel } from './StudentPaymentsPanel';
import type {
  PortalCourseDto,
  StudentAccountDto,
  TeacherEvaluationDto,
  TeacherEvaluationPayload,
} from '../../services/portalService';
import type { RequestPayload, StudentRequestDto } from '../../services/requestService';

interface StudentServicesPanelProps {
  requests: StudentRequestDto[];
  courses: PortalCourseDto[];
  loading: boolean;
  downloading: boolean;
  cancelingId: number | null;
  onDownloadEnrollment: () => void;
  onCancel: (request: StudentRequestDto) => void;
  onCreateRequest: (payload: RequestPayload) => Promise<string | null>;
  onGoToCourses?: () => void;
  evaluations: TeacherEvaluationDto[];
  evaluationsLoading: boolean;
  savingEvaluationSectionId: number | null;
  onSaveEvaluation: (sectionId: number, payload: TeacherEvaluationPayload) => Promise<string | null>;
  account: StudentAccountDto | null;
  accountLoading: boolean;
}

type ServicesTab = 'constancias' | 'solicitudes' | 'evaluacion' | 'pagos';

const SERVICE_TAB_KEYS: ServicesTab[] = ['constancias', 'solicitudes', 'evaluacion', 'pagos'];

const SERVICE_TAB_IDS: Record<ServicesTab, string> = {
  constancias: 'student-services-tab-certificates',
  solicitudes: 'student-services-tab-requests',
  evaluacion: 'student-services-tab-evaluation',
  pagos: 'student-services-tab-payments',
};

const REQUEST_TYPES = [
  { value: 'CAMBIO_SECCION', label: 'Cambio de sección' },
  { value: 'RETIRO_CURSO', label: 'Retiro de curso' },
  { value: 'OTRO', label: 'Otra solicitud' },
];

const TYPE_LABELS: Record<string, string> = {
  CAMBIO_SECCION: 'Cambio de sección',
  RETIRO_CURSO: 'Retiro de curso',
  OTRO: 'Otra solicitud',
};

const STATUS_LABELS: Record<string, string> = {
  PENDIENTE: 'Pendiente',
  APROBADA: 'Aprobada',
  RECHAZADA: 'Rechazada',
  CANCELADA: 'Cancelada',
};

const STATUS_VARIANTS = {
  PENDIENTE: 'warning',
  APROBADA: 'success',
  RECHAZADA: 'danger',
  CANCELADA: 'outline',
} as const;

const formatDateTime = (value?: string | null): string => {
  if (!value) return '—';
  const date = new Date(value);
  return Number.isNaN(date.getTime())
    ? value
    : date.toLocaleString('es-PE', { dateStyle: 'medium', timeStyle: 'short' });
};

/** Centro de trámites y constancias del estudiante. */
export const StudentServicesPanel = ({
  requests,
  courses,
  loading,
  downloading,
  cancelingId,
  onDownloadEnrollment,
  onCancel,
  onCreateRequest,
  onGoToCourses,
  evaluations,
  evaluationsLoading,
  savingEvaluationSectionId,
  onSaveEvaluation,
  account,
  accountLoading,
}: StudentServicesPanelProps) => {
  const [tab, setTab] = useState<ServicesTab>('constancias');
  const [modalOpen, setModalOpen] = useState(false);
  const [form, setForm] = useState({
    type: 'CAMBIO_SECCION',
    sectionId: '',
    reason: '',
  });
  const [formError, setFormError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const pendingRequests = useMemo(
    () => requests.filter((request) => request.status === 'PENDIENTE').length,
    [requests]
  );

  const handleTabKeyDown = (event: React.KeyboardEvent<HTMLButtonElement>, current: ServicesTab) => {
    if (!['ArrowRight', 'ArrowLeft', 'Home', 'End'].includes(event.key)) return;
    event.preventDefault();
    const index = SERVICE_TAB_KEYS.indexOf(current);
    let nextIndex = index;
    if (event.key === 'ArrowRight') nextIndex = (index + 1) % SERVICE_TAB_KEYS.length;
    else if (event.key === 'ArrowLeft') nextIndex = (index - 1 + SERVICE_TAB_KEYS.length) % SERVICE_TAB_KEYS.length;
    else if (event.key === 'Home') nextIndex = 0;
    else if (event.key === 'End') nextIndex = SERVICE_TAB_KEYS.length - 1;
    const next = SERVICE_TAB_KEYS[nextIndex];
    setTab(next);
    window.requestAnimationFrame(() => document.getElementById(SERVICE_TAB_IDS[next])?.focus());
  };

  const openModal = () => {
    setForm({
      type: 'CAMBIO_SECCION',
      sectionId: courses[0]?.sectionId ? String(courses[0].sectionId) : '',
      reason: '',
    });
    setFormError(null);
    setModalOpen(true);
  };

  const submit = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const reason = form.reason.trim();
    if (reason.length < 10) {
      setFormError('Describe el motivo con al menos 10 caracteres.');
      return;
    }
    if (form.type !== 'OTRO' && !form.sectionId) {
      setFormError('Selecciona el curso relacionado con la solicitud.');
      return;
    }

    setSaving(true);
    const error = await onCreateRequest({
      type: form.type,
      sectionId: form.type === 'OTRO' ? null : Number(form.sectionId),
      reason,
    });
    setSaving(false);
    if (error) {
      setFormError(error);
      return;
    }
    setModalOpen(false);
    setTab('solicitudes');
  };

  return (
    <div className="student-services">
      <div className="student-services__tabs" role="tablist" aria-label="Trámites académicos">
        <button
          type="button"
          role="tab"
          id="student-services-tab-certificates"
          aria-controls="student-services-panel-certificates"
          aria-selected={tab === 'constancias'}
          tabIndex={tab === 'constancias' ? 0 : -1}
          className={`student-services__tab${tab === 'constancias' ? ' is-active' : ''}`}
          onClick={() => setTab('constancias')}
          onKeyDown={(event) => handleTabKeyDown(event, 'constancias')}
        >
          <FileText size={15} aria-hidden="true" /> Constancias
        </button>
        <button
          type="button"
          role="tab"
          id="student-services-tab-requests"
          aria-controls="student-services-panel-requests"
          aria-selected={tab === 'solicitudes'}
          tabIndex={tab === 'solicitudes' ? 0 : -1}
          className={`student-services__tab${tab === 'solicitudes' ? ' is-active' : ''}`}
          onClick={() => setTab('solicitudes')}
          onKeyDown={(event) => handleTabKeyDown(event, 'solicitudes')}
        >
          <Inbox size={15} aria-hidden="true" /> Solicitudes
          {pendingRequests > 0 && <span className="student-services__count">{pendingRequests}</span>}
        </button>
        <button
          type="button"
          role="tab"
          id="student-services-tab-evaluation"
          aria-controls="student-services-panel-evaluation"
          aria-selected={tab === 'evaluacion'}
          tabIndex={tab === 'evaluacion' ? 0 : -1}
          className={`student-services__tab${tab === 'evaluacion' ? ' is-active' : ''}`}
          onClick={() => setTab('evaluacion')}
          onKeyDown={(event) => handleTabKeyDown(event, 'evaluacion')}
        >
          <Star size={15} aria-hidden="true" /> Evaluación docente
        </button>
        <button
          type="button"
          role="tab"
          id="student-services-tab-payments"
          aria-controls="student-services-panel-payments"
          aria-selected={tab === 'pagos'}
          tabIndex={tab === 'pagos' ? 0 : -1}
          className={`student-services__tab${tab === 'pagos' ? ' is-active' : ''}`}
          onClick={() => setTab('pagos')}
          onKeyDown={(event) => handleTabKeyDown(event, 'pagos')}
        >
          <CreditCard size={15} aria-hidden="true" /> Pagos
          {account && account.overdueCount > 0 && (
            <span className="student-services__count">{account.overdueCount}</span>
          )}
        </button>
      </div>

      <div
        className="student-services__body"
        id="student-services-panel-certificates"
        role="tabpanel"
        aria-labelledby="student-services-tab-certificates"
        hidden={tab !== 'constancias'}
      >
        <div className="service-card-grid">
          <article className="service-card">
            <span className="service-card__icon"><FileText size={20} aria-hidden="true" /></span>
            <div className="service-card__body">
              <strong>Constancia de matrícula</strong>
              <p>Documento oficial con tu matrícula vigente, cursos, docente y estado académico.</p>
            </div>
            <Button
              size="sm"
              variant="secondary"
              leftIcon={<Download size={14} />}
              onClick={onDownloadEnrollment}
              isLoading={downloading}
            >
              Descargar PDF
            </Button>
          </article>
          <article className="service-card">
            <span className="service-card__icon"><FileText size={20} aria-hidden="true" /></span>
            <div className="service-card__body">
              <strong>Constancia de notas</strong>
              <p>Descarga la constancia de cada curso desde el detalle en “Cursos del periodo”.</p>
            </div>
            <Button
              size="sm"
              variant="ghost"
              onClick={onGoToCourses}
              disabled={!onGoToCourses}
            >
              Ir a cursos
            </Button>
          </article>
        </div>
      </div>

      <div
        className="student-services__body"
        id="student-services-panel-requests"
        role="tabpanel"
        aria-labelledby="student-services-tab-requests"
        hidden={tab !== 'solicitudes'}
      >
        <div className="student-services__toolbar">
          <div>
            <strong>Solicitudes registradas</strong>
            <p>Consulta el estado y la respuesta de la administración.</p>
          </div>
          <Button size="sm" leftIcon={<Plus size={14} />} onClick={openModal}>
            Nueva solicitud
          </Button>
        </div>

        {loading ? (
          <p className="student-services__empty">Cargando solicitudes...</p>
        ) : requests.length === 0 ? (
          <EmptyState
            compact
            icon={<Inbox size={22} />}
            title="Sin solicitudes registradas"
            description="Puedes solicitar un cambio de sección, retiro de curso u otra gestión académica."
            action={(
              <Button size="sm" leftIcon={<Plus size={14} />} onClick={openModal}>
                Nueva solicitud
              </Button>
            )}
          />
        ) : (
          <ul className="service-request-list">
            {requests.map((request) => {
              const statusKey = request.status.toLowerCase();
              return (
                <li className={`service-request is-${statusKey}`} key={request.id}>
                  <div className="service-request__main">
                    <div className="service-request__head">
                      <strong className="service-request__type">
                        {TYPE_LABELS[request.type] ?? request.type}
                      </strong>
                      {request.courseCode && (
                        <span className="service-request__course">
                          {request.courseCode}-{request.sectionCode} · {request.courseName}
                        </span>
                      )}
                      <span className="service-request__date">
                        {formatDateTime(request.createdAt)}
                      </span>
                    </div>
                    <p className="service-request__line" title={request.reason}>
                      <span className="service-request__label">Motivo</span>
                      <span className="service-request__text">{request.reason}</span>
                    </p>
                    {request.response && (
                      <p
                        className="service-request__line service-request__line--answer"
                        title={request.response}
                      >
                        <span className="service-request__label">Respuesta</span>
                        <span className="service-request__text">{request.response}</span>
                      </p>
                    )}
                  </div>
                  <div className="service-request__side">
                    <Badge
                      variant={STATUS_VARIANTS[request.status as keyof typeof STATUS_VARIANTS] ?? 'outline'}
                      size="sm"
                    >
                      {STATUS_LABELS[request.status] ?? request.status}
                    </Badge>
                    <span className="service-request__stamp">
                      {request.resolvedAt
                        ? `Resuelta el ${formatDateTime(request.resolvedAt)}`
                        : 'Pendiente de revisión'}
                    </span>
                    {request.status === 'PENDIENTE' && (
                      <Button
                        size="sm"
                        variant="ghost"
                        leftIcon={<XCircle size={14} />}
                        onClick={() => onCancel(request)}
                        isLoading={cancelingId === request.id}
                      >
                        Cancelar solicitud
                      </Button>
                    )}
                  </div>
                </li>
              );
            })}
          </ul>
        )}
      </div>

      <div
        className="student-services__body"
        id="student-services-panel-evaluation"
        role="tabpanel"
        aria-labelledby="student-services-tab-evaluation"
        hidden={tab !== 'evaluacion'}
      >
        {evaluationsLoading ? (
          <p className="student-services__empty">Cargando evaluaciones...</p>
        ) : (
          <TeacherEvaluationPanel
            courses={courses}
            evaluations={evaluations}
            savingSectionId={savingEvaluationSectionId}
            onSave={onSaveEvaluation}
          />
        )}
      </div>

      <div
        className="student-services__body"
        id="student-services-panel-payments"
        role="tabpanel"
        aria-labelledby="student-services-tab-payments"
        hidden={tab !== 'pagos'}
      >
        <StudentPaymentsPanel account={account} loading={accountLoading} />
      </div>

      {modalOpen && (
        <Modal
          title="Nueva solicitud académica"
          subtitle="La administración revisará tu solicitud y registrará una respuesta."
          icon={<Inbox size={20} />}
          maxWidth="600px"
          onClose={() => setModalOpen(false)}
        >
          <form className="modal-form" onSubmit={submit}>
            <div className="field">
              <label className="field-label" htmlFor="request-type">Tipo de solicitud</label>
              <Select
                id="request-type"
                style={academicInputStyle}
                value={form.type}
                onChange={(event) => setForm((current) => ({ ...current, type: event.target.value }))}
              >
                {REQUEST_TYPES.map((type) => (
                  <option key={type.value} value={type.value}>{type.label}</option>
                ))}
              </Select>
            </div>

            {form.type !== 'OTRO' && (
              <div className="field">
                <label className="field-label" htmlFor="request-section">Curso relacionado</label>
                <Select
                  id="request-section"
                  style={academicInputStyle}
                  value={form.sectionId}
                  onChange={(event) => setForm((current) => ({ ...current, sectionId: event.target.value }))}
                >
                  <option value="">— Selecciona un curso —</option>
                  {courses.map((course) => (
                    <option key={course.sectionId} value={course.sectionId}>
                      {course.courseCode}-{course.sectionCode} · {course.courseName}
                    </option>
                  ))}
                </Select>
                {form.type === 'CAMBIO_SECCION' && (
                  <span className="field-hint">
                    Coordinación elegirá la sección destino al aprobar la solicitud.
                  </span>
                )}
                {form.type === 'RETIRO_CURSO' && (
                  <span className="field-hint">
                    Si la solicitud es aprobada, la matrícula del curso pasará a RETIRADO.
                  </span>
                )}
              </div>
            )}

            <div className="field">
              <label className="field-label" htmlFor="request-reason">Motivo</label>
              <textarea
                id="request-reason"
                style={{ ...academicInputStyle, minHeight: '110px', resize: 'vertical' }}
                value={form.reason}
                onChange={(event) => setForm((current) => ({ ...current, reason: event.target.value }))}
                maxLength={1000}
                rows={4}
                placeholder="Explica el motivo de tu solicitud con el mayor detalle posible."
                data-autofocus
                required
              />
              <span className="field-hint">{form.reason.length}/1000 caracteres</span>
            </div>

            {formError && <p className="form-error" role="alert">{formError}</p>}

            <div className="modal-form-footer">
              <Button type="button" variant="secondary" onClick={() => setModalOpen(false)}>
                Cancelar
              </Button>
              <Button type="submit" isLoading={saving}>
                Registrar solicitud
              </Button>
            </div>
          </form>
        </Modal>
      )}
    </div>
  );
};
