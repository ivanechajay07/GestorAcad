import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  AlertCircle,
  Calendar,
  CheckCircle2,
  ClipboardCheck,
  MessageSquare,
  Search,
  UserRound,
  XCircle,
} from 'lucide-react';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { EmptyState } from '../components/ui/EmptyState';
import { FormField } from '../components/ui/FormField';
import { LoadingSpinner } from '../components/ui/LoadingSpinner';
import { Modal } from '../components/ui/Modal';
import { PageHeader } from '../components/ui/PageHeader';
import { SectionHeader } from '../components/ui/SectionHeader';
import { Select } from '../components/ui/Select';
import { academicInputStyle } from '../components/academic/AcademicUi';
import { approvalService } from '../services/approvalService';
import type { TeacherRequestDto } from '../services/approvalService';
import { useToast } from '../contexts/ToastContext';
import { getApiErrorMessage } from '../utils/apiErrors';

type RequestFilter = 'PENDIENTE' | 'ALL' | 'APROBADA' | 'RECHAZADA';

const formatDate = (value?: string | null): string => {
  if (!value) return '—';
  const date = new Date(value);
  return Number.isNaN(date.getTime())
    ? value
    : date.toLocaleString('es-PE', { dateStyle: 'medium', timeStyle: 'short' });
};

const statusVariant = (status: string) =>
  status === 'APROBADA' ? 'success' : status === 'RECHAZADA' ? 'danger' : 'warning';

const statusLabel = (status: string) =>
  status === 'APROBADA' ? 'Aprobada' : status === 'RECHAZADA' ? 'Rechazada' : 'Pendiente';

const typeLabel = (type: string) =>
  type === 'CAMBIO_NOTA'
    ? 'Cambio de nota'
    : type === 'CIERRE_ACTA'
      ? 'Cierre de acta'
      : type === 'RECTIFICACION_ACTA'
        ? 'Rectificación de acta'
        : type;

const typeVariant = (type: string): 'info' | 'warning' | 'success' =>
  type === 'CAMBIO_NOTA' ? 'info' : type === 'CIERRE_ACTA' ? 'success' : 'warning';

const resolutionHint = (request: TeacherRequestDto, approve: boolean): string => {
  if (!approve) return 'La solicitud quedará rechazada y el docente recibirá la respuesta.';
  if (request.type === 'CAMBIO_NOTA') {
    return 'Se actualizará la nota y, si el acta estaba cerrada, se recalculará automáticamente.';
  }
  if (request.type === 'CIERRE_ACTA') {
    return 'El acta se cerrará, se calcularán los promedios y quedará firmada con un hash SHA-256.';
  }
  return 'El acta volverá a estado abierta para que el docente pueda corregir.';
};

export const ApprovalsPage: React.FC = () => {
  const toast = useToast();
  const [requests, setRequests] = useState<TeacherRequestDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [filter, setFilter] = useState<RequestFilter>('PENDIENTE');
  const [query, setQuery] = useState('');
  const [sortOrder, setSortOrder] = useState<'recent' | 'old'>('recent');
  const [selected, setSelected] = useState<TeacherRequestDto | null>(null);
  const [decision, setDecision] = useState<'approve' | 'reject'>('approve');
  const [response, setResponse] = useState('');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const result = await approvalService.listRequests();
      setRequests(result.data);
    } catch {
      toast.error('No se pudieron cargar las solicitudes docentes.');
    } finally {
      setLoading(false);
    }
  }, [toast]);

  useEffect(() => {
    void load();
  }, [load]);

  const filtered = useMemo(() => {
    const term = query.trim().toLocaleLowerCase();
    const list = requests.filter((request) => {
      if (filter === 'PENDIENTE' && request.status !== 'PENDIENTE') return false;
      if (filter === 'APROBADA' && request.status !== 'APROBADA') return false;
      if (filter === 'RECHAZADA' && request.status !== 'RECHAZADA') return false;
      if (!term) return true;
      return `${request.courseCode} ${request.sectionCode} ${request.courseName} ${request.teacherName} ${request.studentName ?? ''} ${request.studentCode ?? ''} ${request.evaluationName ?? ''}`
        .toLocaleLowerCase()
        .includes(term);
    });
    const factor = sortOrder === 'old' ? 1 : -1;
    return [...list].sort((a, b) => (a.createdAt ?? '').localeCompare(b.createdAt ?? '') * factor);
  }, [requests, filter, query, sortOrder]);

  const pendingCount = requests.filter((request) => request.status === 'PENDIENTE').length;
  const countByFilter = (value: RequestFilter) => (
    value === 'ALL' ? requests.length : requests.filter((request) => request.status === value).length
  );

  const openDecision = (request: TeacherRequestDto, next: 'approve' | 'reject') => {
    setSelected(request);
    setDecision(next);
    setResponse('');
    setError(null);
  };

  const submitDecision = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!selected) return;
    setSaving(true);
    setError(null);
    try {
      const result = await approvalService.resolveRequest(selected.id, {
        approve: decision === 'approve',
        response: response.trim() || undefined,
      });
      setRequests((items) => items.map((item) => item.id === selected.id ? result.data : item));
      setSelected(null);
      toast.success(decision === 'approve' ? 'Solicitud aprobada.' : 'Solicitud rechazada.');
    } catch (err) {
      setError(getApiErrorMessage(err, 'No se pudo resolver la solicitud.'));
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="page-stack approvals-page">
      <PageHeader
        title="Aprobaciones docentes"
        subtitle="Cambios de nota, cierres y rectificaciones de acta enviadas por los docentes."
        icon={<ClipboardCheck size={26} color="#ffffff" />}
        breadcrumbs={[{ label: 'Administración' }, { label: 'Aprobaciones' }]}
        badges={<Badge variant={pendingCount > 0 ? 'warning' : 'success'} size="sm">{pendingCount} pendientes</Badge>}
        stats={[
          { label: 'Pendientes', value: pendingCount },
          { label: 'Total', value: requests.length },
        ]}
      />

      <section className="glass-panel teacher-panel" aria-label="Solicitudes docentes">
        <SectionHeader
          compact
          icon={<ClipboardCheck size={18} />}
          eyebrow="Coordinación"
          title="Bandeja de solicitudes"
          description="Revisa el motivo, la nota anterior y la nota solicitada antes de resolver."
          aside={
            <Badge variant="outline" size="sm">
              {filtered.length} visibles
            </Badge>
          }
        />

        <div className="approvals-toolbar">
          <div className="approvals-tabs" role="tablist" aria-label="Filtrar aprobaciones por estado">
            {([
              ['PENDIENTE', 'Pendientes'],
              ['ALL', 'Todas'],
              ['APROBADA', 'Aprobadas'],
              ['RECHAZADA', 'Rechazadas'],
            ] as const).map(([value, label]) => (
              <button
                key={value}
                type="button"
                role="tab"
                aria-selected={filter === value}
                className={`approvals-tab${filter === value ? ' is-active' : ''}`}
                onClick={() => setFilter(value)}
              >
                {label}
                <span>{countByFilter(value)}</span>
              </button>
            ))}
          </div>

          <div className="approvals-toolbar__actions">
            <div className="search-box">
              <Search size={15} color="var(--text-muted)" aria-hidden="true" />
              <input
                type="search"
                value={query}
                onChange={(event) => setQuery(event.target.value)}
                placeholder="Buscar por docente, curso, estudiante o evaluación..."
                aria-label="Buscar aprobaciones docentes"
              />
            </div>
            <Select
              style={{ ...academicInputStyle, width: 'auto' }}
              value={sortOrder}
              onChange={(event) => setSortOrder(event.target.value as 'recent' | 'old')}
              aria-label="Ordenar aprobaciones"
            >
              <option value="recent">Más recientes</option>
              <option value="old">Más antiguas</option>
            </Select>
            {(query || filter !== 'PENDIENTE') && (
              <Button
                size="sm"
                variant="ghost"
                onClick={() => {
                  setQuery('');
                  setFilter('PENDIENTE');
                }}
              >
                Limpiar filtros
              </Button>
            )}
          </div>
        </div>

        {loading ? (
          <LoadingSpinner message="Cargando solicitudes..." />
        ) : filtered.length === 0 ? (
          <EmptyState
            compact
            icon={<CheckCircle2 size={22} />}
            title={
              query
                ? 'Sin coincidencias para la búsqueda'
                : filter === 'PENDIENTE'
                  ? 'Sin solicitudes pendientes'
                  : 'Sin solicitudes registradas'
            }
            description={
              query
                ? 'Prueba con otro curso, docente o estudiante, o limpia los filtros.'
                : 'Cuando un docente solicite un cambio de nota, un cierre o una rectificación de acta, aparecerá aquí.'
            }
            action={
              query ? (
                <Button size="sm" variant="secondary" onClick={() => setQuery('')}>
                  Limpiar búsqueda
                </Button>
              ) : undefined
            }
          />
        ) : (
          <ul className="approval-list">
            {filtered.map((request) => {
              const statusKey = request.status.toLowerCase();
              const scoreDetail = request.oldScore != null || request.newScore != null
                ? `${request.oldScore ?? '—'} → ${request.newScore ?? '—'}`
                : null;
              return (
                <li className={`approval-card is-${statusKey}`} key={request.id}>
                  <div className="approval-card__main">
                    <header className="approval-card__head">
                      <Badge variant={typeVariant(request.type)} size="sm">
                        {typeLabel(request.type)}
                      </Badge>
                      <strong className="approval-card__course">
                        {request.courseCode}-{request.sectionCode} · {request.courseName}
                      </strong>
                      <span className="approval-card__date">
                        <Calendar size={12} aria-hidden="true" />
                        {formatDate(request.createdAt)}
                      </span>
                    </header>

                    <div className="approval-card__facts">
                      <span className="approval-card__fact">
                        Docente <strong>{request.teacherName}</strong>
                        {request.periodCode && (
                          <>
                            <span className="approval-card__sep">·</span>
                            {request.periodCode}
                          </>
                        )}
                      </span>
                      {request.studentName && (
                        <span className="approval-card__fact">
                          <UserRound size={11} aria-hidden="true" />
                          <strong>{request.studentName}</strong>
                          {request.studentCode && (
                            <>
                              <span className="approval-card__sep">·</span>
                              {request.studentCode}
                            </>
                          )}
                        </span>
                      )}
                      {request.evaluationName && (
                        <span className="approval-card__fact">
                          Evaluación <strong>{request.evaluationName}</strong>
                          {scoreDetail && (
                            <>
                              <span className="approval-card__sep">·</span>
                              {scoreDetail}
                            </>
                          )}
                        </span>
                      )}
                    </div>

                    <p className="approval-card__reason" title={request.reason}>
                      <span className="approval-card__label">Motivo</span>
                      <span className="approval-card__text">{request.reason}</span>
                    </p>
                    {request.response && (
                      <p
                        className="approval-card__reason approval-card__reason--answer"
                        title={request.response}
                      >
                        <span className="approval-card__label">Respuesta</span>
                        <span className="approval-card__text">{request.response}</span>
                      </p>
                    )}
                  </div>

                  <div className="approval-card__side">
                    <Badge variant={statusVariant(request.status)} size="sm">
                      {statusLabel(request.status)}
                    </Badge>
                    <span className="approval-card__stamp">
                      {request.status === 'PENDIENTE'
                        ? 'Pendiente de decisión académica'
                        : `Resuelta ${formatDate(request.reviewedAt)}${request.reviewedBy ? ` · ${request.reviewedBy}` : ''}`}
                    </span>
                    {request.status === 'PENDIENTE' && (
                      <div className="approval-card__actions">
                        <Button size="sm" leftIcon={<CheckCircle2 size={14} />} onClick={() => openDecision(request, 'approve')}>
                          Aprobar
                        </Button>
                        <Button size="sm" variant="secondary" leftIcon={<XCircle size={14} />} onClick={() => openDecision(request, 'reject')}>
                          Rechazar
                        </Button>
                      </div>
                    )}
                  </div>
                </li>
              );
            })}
          </ul>
        )}
      </section>

      {selected && (
        <Modal
          title={decision === 'approve' ? 'Aprobar solicitud' : 'Rechazar solicitud'}
          subtitle={`${selected.courseCode}-${selected.sectionCode} · ${selected.teacherName}`}
          icon={<MessageSquare size={20} />}
          maxWidth="560px"
          isDirty={response.trim().length > 0}
          onClose={() => setSelected(null)}
        >
          <form className="modal-form" onSubmit={submitDecision}>
            {error && (
              <div className="form-error-banner" role="alert">
                <AlertCircle size={15} />
                <span>{error}</span>
              </div>
            )}
            <p className="section-callout is-info" style={{ margin: 0 }}>
              {resolutionHint(selected, decision === 'approve')}
            </p>
            <FormField
              label="Respuesta para el docente"
              htmlFor="approval-response"
              optional
              valid={response.trim().length > 0}
              hint={`${response.length}/500 caracteres`}
            >
              <textarea
                id="approval-response"
                className="field-input"
                value={response}
                onChange={(event) => setResponse(event.target.value)}
                maxLength={500}
                rows={4}
                placeholder="Explica la decisión o indica los pasos a seguir."
              />
            </FormField>
            <div className="modal-form-footer">
              <Button type="button" variant="secondary" onClick={() => setSelected(null)}>
                Cancelar
              </Button>
              <Button
                type="submit"
                variant={decision === 'approve' ? 'primary' : 'danger'}
                isLoading={saving}
              >
                {decision === 'approve' ? 'Aprobar solicitud' : 'Rechazar solicitud'}
              </Button>
            </div>
          </form>
        </Modal>
      )}
    </div>
  );
};
