import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  AlertCircle,
  BookOpen,
  Calendar,
  CheckCircle2,
  Clock,
  Inbox,
  MessageSquareText,
  Search,
  Tag,
  UserCheck,
  XCircle,
} from 'lucide-react';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { FormField } from '../components/ui/FormField';
import { LoadingSpinner } from '../components/ui/LoadingSpinner';
import { Modal } from '../components/ui/Modal';
import { PageHeader } from '../components/ui/PageHeader';
import { Pagination } from '../components/ui/Pagination';
import { SectionHeader } from '../components/ui/SectionHeader';
import { Select } from '../components/ui/Select';
import { useToast } from '../contexts/ToastContext';
import { academicService } from '../services/academicService';
import type { SectionDto } from '../services/academicService';
import { requestService } from '../services/requestService';
import type { StudentRequestDto } from '../services/requestService';
import { academicInputStyle } from '../components/academic/AcademicUi';
import { getApiErrorMessage } from '../utils/apiErrors';
import { formatApiDateTime } from '../utils/date';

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

const TYPE_VARIANTS = {
  CAMBIO_SECCION: 'primary',
  RETIRO_CURSO: 'warning',
  OTRO: 'outline',
} as const;

const STATUS_TABS = [
  { value: 'ALL', label: 'Todas' },
  { value: 'PENDIENTE', label: 'Pendientes' },
  { value: 'APROBADA', label: 'Aprobadas' },
  { value: 'RECHAZADA', label: 'Rechazadas' },
  { value: 'CANCELADA', label: 'Canceladas' },
] as const;

const formatDateTime = (value?: string | null): string => formatApiDateTime(value);

const formatTargetSectionOption = (section: SectionDto): string => {
  const sectionCode = [section.courseCode, section.code].filter(Boolean).join('-');
  let available: number | null = null;
  if (typeof section.available === 'number') {
    available = section.available;
  } else if (typeof section.capacity === 'number' && typeof section.enrolledCount === 'number') {
    available = Math.max(0, section.capacity - section.enrolledCount);
  }
  const parts = [
    sectionCode || `Sección ${section.id ?? ''}`.trim(),
    section.courseName,
    section.periodCode,
    section.teacherName ?? 'Docente por asignar',
  ].filter((part): part is string => Boolean(part));
  const label = parts.join(' — ');
  if (available === null) return label;
  return `${label} · ${available} cupo${available === 1 ? '' : 's'} disponible${available === 1 ? '' : 's'}`;
};

/**
 * Secciones candidatas para un cambio de sección: activas, del mismo periodo,
 * excluyendo la sección actual. Si el curso no tiene otra sección, se ofrecen
 * las secciones activas del periodo como alternativa.
 */
const selectTargetSections = (
  sections: SectionDto[],
  request: StudentRequestDto | null,
): SectionDto[] => {
  if (!request) return [];
  const active = sections.filter((section) => (
    section.active !== false
    && typeof section.id === 'number'
    && section.id !== request.sectionId
  ));
  const samePeriod = request.periodCode
    ? active.filter((section) => section.periodCode === request.periodCode)
    : active;
  if (!request.courseCode) return samePeriod;
  // El backend exige que la sección destino sea del mismo curso y periodo.
  // Si no hay otra sección del curso, la lista queda vacía en lugar de
  // ofrecer secciones de otros cursos que serían rechazadas.
  return samePeriod.filter((section) => section.courseCode === request.courseCode);
};

export const RequestsPage: React.FC = () => {
  const toast = useToast();
  const [requests, setRequests] = useState<StudentRequestDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [query, setQuery] = useState('');
  const [status, setStatus] = useState('ALL');
  const [sortOrder, setSortOrder] = useState<'recent' | 'old' | 'student'>('recent');
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(12);
  const [selected, setSelected] = useState<StudentRequestDto | null>(null);
  const [resolutionStatus, setResolutionStatus] = useState<'APROBADA' | 'RECHAZADA'>('APROBADA');
  const [response, setResponse] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [sections, setSections] = useState<SectionDto[]>([]);
  const [sectionsLoading, setSectionsLoading] = useState(false);
  const [sectionsError, setSectionsError] = useState<string | null>(null);
  const [targetSectionId, setTargetSectionId] = useState('');
  const [targetSectionError, setTargetSectionError] = useState<string | null>(null);

  useEffect(() => {
    requestService
      .getAllRequests()
      .then((res) => setRequests(res.data))
      .catch(() => toast.error('No se pudieron cargar las solicitudes'))
      .finally(() => setLoading(false));
  }, [toast]);

  const loadSections = useCallback(async () => {
    setSectionsLoading(true);
    setSectionsError(null);
    try {
      const result = await academicService.getSections();
      setSections(result.data);
    } catch (err) {
      setSections([]);
      setSectionsError(getApiErrorMessage(err, 'No se pudieron cargar las secciones disponibles.'));
    } finally {
      setSectionsLoading(false);
    }
  }, []);

  const totals = useMemo(() => ({
    total: requests.length,
    pending: requests.filter((request) => request.status === 'PENDIENTE').length,
    approved: requests.filter((request) => request.status === 'APROBADA').length,
    rejected: requests.filter((request) => request.status === 'RECHAZADA').length,
    cancelled: requests.filter((request) => request.status === 'CANCELADA').length,
  }), [requests]);

  const filtered = useMemo(() => {
    const term = query.trim().toLocaleLowerCase();
    const list = requests.filter((request) => {
      if (status !== 'ALL' && request.status !== status) return false;
      if (!term) return true;
      return `${request.studentName} ${request.studentCode} ${request.courseCode ?? ''} ${request.courseName ?? ''}`
        .toLocaleLowerCase()
        .includes(term);
    });
    if (sortOrder === 'student') {
      return [...list].sort((a, b) => a.studentName.localeCompare(b.studentName, 'es'));
    }
    const factor = sortOrder === 'old' ? 1 : -1;
    return [...list].sort((a, b) => (a.createdAt ?? '').localeCompare(b.createdAt ?? '') * factor);
  }, [requests, status, query, sortOrder]);

  const totalPages = Math.max(1, Math.ceil(filtered.length / pageSize));
  const safePage = Math.min(page, totalPages);
  const pagedRows = useMemo(
    () => filtered.slice((safePage - 1) * pageSize, safePage * pageSize),
    [filtered, safePage, pageSize],
  );

  const targetSections = useMemo(
    () => selectTargetSections(sections, selected),
    [sections, selected],
  );
  const requiresTargetSection = Boolean(
    selected
    && selected.status === 'PENDIENTE'
    && selected.type === 'CAMBIO_SECCION'
    && resolutionStatus === 'APROBADA'
  );
  const targetSectionBlocked = requiresTargetSection
    && (sectionsLoading || Boolean(sectionsError) || targetSections.length === 0);

  const clearFilters = () => {
    setQuery('');
    setStatus('ALL');
    setPage(1);
  };

  const countByStatus = (value: string) => (
    value === 'ALL' ? requests.length : requests.filter((request) => request.status === value).length
  );

  const openRequest = useCallback((request: StudentRequestDto) => {
    setSelected(request);
    setResolutionStatus('APROBADA');
    setResponse(request.response ?? '');
    setError(null);
    setSectionsError(null);
    setTargetSectionId('');
    setTargetSectionError(null);
    if (request.status === 'PENDIENTE' && request.type === 'CAMBIO_SECCION') {
      void loadSections();
    }
  }, [loadSections]);

  const resolve = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!selected) return;
    if (resolutionStatus === 'RECHAZADA' && !response.trim()) {
      setError('Indica el motivo del rechazo.');
      return;
    }

    const needsTargetSection = selected.type === 'CAMBIO_SECCION'
      && resolutionStatus === 'APROBADA';
    let targetSection: SectionDto | undefined;
    if (needsTargetSection) {
      if (sectionsLoading) {
        setError('Espera a que se carguen las secciones disponibles.');
        return;
      }
      if (sectionsError) {
        setError('No se pudieron cargar las secciones. Reintenta antes de aprobar la solicitud.');
        return;
      }
      if (targetSections.length === 0) {
        setError('No hay secciones alternativas activas para aprobar el cambio.');
        return;
      }
      targetSection = targetSections.find((section) => String(section.id) === targetSectionId);
      if (!targetSection || typeof targetSection.id !== 'number') {
        setTargetSectionError('Selecciona la sección destino para aprobar la solicitud.');
        return;
      }
    }

    setError(null);
    setTargetSectionError(null);
    setSaving(true);
    try {
      const result = await requestService.resolveRequest(
        selected.id,
        resolutionStatus,
        response.trim() || undefined,
        targetSection?.id
      );
      setRequests((current) => current.map((item) =>
        item.id === selected.id ? result.data : item
      ));
      setSelected(null);
      toast.success(
        resolutionStatus === 'APROBADA'
          ? 'Solicitud aprobada correctamente.'
          : 'Solicitud rechazada correctamente.'
      );
    } catch (err) {
      setError(getApiErrorMessage(err, 'No se pudo resolver la solicitud.'));
    } finally {
      setSaving(false);
    }
  };

  const isModalDirty = Boolean(
    selected
    && selected.status === 'PENDIENTE'
    && (
      response !== (selected.response ?? '')
      || resolutionStatus !== 'APROBADA'
      || targetSectionId !== (selected.targetSectionId != null ? String(selected.targetSectionId) : '')
    ),
  );

  return (
    <div className="page-stack">
      <PageHeader
        title="Solicitudes académicas"
        subtitle="Trámites enviados por los estudiantes"
        icon={<Inbox size={26} color="#ffffff" />}
        breadcrumbs={[{ label: 'Gestión académica' }, { label: 'Solicitudes' }]}
        stats={[
          { label: 'Total', value: totals.total },
          { label: 'Pendientes', value: totals.pending },
          { label: 'Aprobadas', value: totals.approved },
          { label: 'Rechazadas', value: totals.rejected },
          { label: 'Canceladas', value: totals.cancelled },
        ]}
      />

      <section className="glass-panel teacher-panel" aria-label="Solicitudes académicas">
        <SectionHeader
          compact
          icon={<Inbox size={18} />}
          eyebrow="Trámites"
          title="Bandeja de solicitudes"
          description="Revisa, aprueba o rechaza las solicitudes de los estudiantes."
          aside={
            <Badge variant="outline" size="sm">
              {filtered.length} de {requests.length}
            </Badge>
          }
        />

        <div className="requests-inbox">
          <div className="requests-inbox__tabs" role="tablist" aria-label="Filtrar solicitudes por estado">
            {STATUS_TABS.map((tab) => {
              const count = countByStatus(tab.value);
              if (tab.value === 'CANCELADA' && count === 0) return null;
              return (
                <button
                  key={tab.value}
                  type="button"
                  role="tab"
                  aria-selected={status === tab.value}
                  className={`requests-tab${status === tab.value ? ' is-active' : ''}`}
                  onClick={() => {
                    setStatus(tab.value);
                    setPage(1);
                  }}
                >
                  {tab.label}
                  <span className="requests-tab__count">{count}</span>
                </button>
              );
            })}
          </div>

          <div className="requests-inbox__toolbar">
            <div className="requests-inbox__search">
              <Search size={16} color="var(--text-muted)" aria-hidden="true" />
              <input
                type="search"
                value={query}
                onChange={(event) => {
                  setQuery(event.target.value);
                  setPage(1);
                }}
                placeholder="Buscar por estudiante, código, curso o docente..."
                aria-label="Buscar solicitud por estudiante, código o curso"
              />
              {query && (
                <button
                  type="button"
                  className="requests-inbox__clear"
                  onClick={() => {
                    setQuery('');
                    setPage(1);
                  }}
                  aria-label="Limpiar búsqueda"
                >
                  <XCircle size={15} aria-hidden="true" />
                </button>
              )}
            </div>
            <div className="requests-inbox__actions">
              <Select
                style={{ ...academicInputStyle, width: 'auto' }}
                value={sortOrder}
                onChange={(event) => {
                  setSortOrder(event.target.value as 'recent' | 'old' | 'student');
                  setPage(1);
                }}
                aria-label="Ordenar solicitudes"
              >
                <option value="recent">Más recientes primero</option>
                <option value="old">Más antiguas primero</option>
                <option value="student">Estudiante A–Z</option>
              </Select>
              {(query || status !== 'ALL') && (
                <Button size="sm" variant="ghost" onClick={clearFilters}>
                  Limpiar filtros
                </Button>
              )}
            </div>
          </div>

          {loading ? (
            <LoadingSpinner message="Cargando solicitudes..." />
          ) : filtered.length === 0 ? (
            <div className="requests-empty">
              <span className="requests-empty__icon" aria-hidden="true">
                <Inbox size={24} />
              </span>
              <strong>Sin solicitudes para mostrar</strong>
              <p>
                {requests.length === 0
                  ? 'Cuando los estudiantes registren trámites, aparecerán en esta bandeja.'
                  : 'Prueba con otro estado o término de búsqueda.'}
              </p>
              {(query || status !== 'ALL') && (
                <Button size="sm" variant="secondary" onClick={clearFilters}>
                  Limpiar filtros
                </Button>
              )}
            </div>
          ) : (
            <div className="requests-list">
              {pagedRows.map((request) => {
                const statusKey = request.status.toLowerCase();
                return (
                  <article className={`request-card is-${statusKey}`} key={request.id}>
                    <div className="request-card__main">
                      <header className="request-card__head">
                        <Badge
                          variant={TYPE_VARIANTS[request.type as keyof typeof TYPE_VARIANTS] ?? 'outline'}
                          size="sm"
                        >
                          {TYPE_LABELS[request.type] ?? request.type}
                        </Badge>
                        <strong className="request-card__course">
                          {request.courseCode
                            ? `${request.courseCode}-${request.sectionCode ?? ''} · ${request.courseName ?? ''}`
                            : 'Solicitud académica'}
                        </strong>
                        <span className="request-card__date">
                          <Calendar size={12} aria-hidden="true" />
                          {formatDateTime(request.createdAt)}
                        </span>
                      </header>

                      <div className="request-card__facts">
                        <span className="request-card__fact">
                          <strong>{request.studentName}</strong>
                          <span className="request-card__sep">·</span>
                          {request.studentCode}
                        </span>
                        {request.periodCode && (
                          <span className="request-card__fact">
                            Periodo <strong>{request.periodCode}</strong>
                          </span>
                        )}
                        {request.targetSectionCode && (
                          <span className="request-card__fact">
                            Sección destino <strong>{request.targetSectionCode}</strong>
                            <span className="request-card__sep">·</span>
                            {request.targetCourseCode ?? '—'}
                          </span>
                        )}
                      </div>

                      <p className="request-card__reason" title={request.reason}>
                        <span className="request-card__label">Motivo</span>
                        <span className="request-card__text">{request.reason}</span>
                      </p>
                      {request.response && (
                        <p
                          className="request-card__reason request-card__reason--answer"
                          title={request.response}
                        >
                          <span className="request-card__label">Respuesta</span>
                          <span className="request-card__text">{request.response}</span>
                        </p>
                      )}
                    </div>

                    <div className="request-card__side">
                      <Badge
                        variant={STATUS_VARIANTS[request.status as keyof typeof STATUS_VARIANTS] ?? 'outline'}
                        size="sm"
                      >
                        {STATUS_LABELS[request.status] ?? request.status}
                      </Badge>
                      <span className="request-card__stamp">
                        {request.resolvedAt
                          ? `Resuelta el ${formatDateTime(request.resolvedAt)}${request.resolvedBy ? ` · ${request.resolvedBy}` : ''}`
                          : 'Pendiente de decisión académica'}
                      </span>
                      <Button
                        size="sm"
                        variant={request.status === 'PENDIENTE' ? 'primary' : 'secondary'}
                        onClick={() => openRequest(request)}
                      >
                        {request.status === 'PENDIENTE' ? 'Resolver' : 'Ver detalle'}
                      </Button>
                    </div>
                  </article>
                );
              })}
            </div>
          )}

          {!loading && filtered.length > 0 && (
            <Pagination
              page={safePage}
              total={filtered.length}
              pageSize={pageSize}
              itemLabel="solicitudes"
              onChange={setPage}
              onPageSizeChange={(nextSize) => {
                setPageSize(nextSize);
                setPage(1);
              }}
            />
          )}
        </div>
      </section>

      {selected && (
        <Modal
          title={selected.status === 'PENDIENTE' ? 'Resolver solicitud' : 'Detalle de la solicitud'}
          subtitle={`${selected.studentName} · ${selected.studentCode}`}
          icon={<Inbox size={20} />}
          maxWidth="620px"
          placement="right"
          isDirty={isModalDirty}
          onClose={() => setSelected(null)}
        >
          <div className="request-detail">
            <div
              className={`request-detail__hero is-${
                STATUS_VARIANTS[selected.status as keyof typeof STATUS_VARIANTS] ?? 'outline'
              }`}
            >
              <div className="request-detail__hero-main">
                <span className="request-detail__hero-icon" aria-hidden="true">
                  {selected.status === 'APROBADA' ? (
                    <CheckCircle2 size={18} />
                  ) : selected.status === 'RECHAZADA' ? (
                    <XCircle size={18} />
                  ) : selected.status === 'PENDIENTE' ? (
                    <Clock size={18} />
                  ) : (
                    <Inbox size={18} />
                  )}
                </span>
                <div>
                  <strong className="request-detail__hero-title">
                    {selected.status === 'PENDIENTE'
                      ? 'Pendiente de revisión'
                      : `Solicitud ${(STATUS_LABELS[selected.status] ?? selected.status).toLowerCase()}`}
                  </strong>
                  <span className="request-detail__hero-sub">
                    {selected.resolvedAt
                      ? `Resuelta el ${formatDateTime(selected.resolvedAt)}${selected.resolvedBy ? ` · por ${selected.resolvedBy}` : ''}`
                      : 'En espera de decisión académica'}
                  </span>
                </div>
              </div>
              <Badge
                variant={STATUS_VARIANTS[selected.status as keyof typeof STATUS_VARIANTS] ?? 'outline'}
                size="sm"
              >
                {STATUS_LABELS[selected.status] ?? selected.status}
              </Badge>
            </div>

            <div className="request-detail__grid">
              <div className="request-detail__cell">
                <span className="request-detail__label">
                  <Tag size={11} aria-hidden="true" /> Tipo de trámite
                </span>
                <strong>{TYPE_LABELS[selected.type] ?? selected.type}</strong>
              </div>
              <div className="request-detail__cell">
                <span className="request-detail__label">
                  <Calendar size={11} aria-hidden="true" /> Registrada
                </span>
                <strong>{formatDateTime(selected.createdAt)}</strong>
              </div>
              <div className="request-detail__cell request-detail__cell--wide">
                <span className="request-detail__label">
                  <BookOpen size={11} aria-hidden="true" /> Asignatura y sección
                </span>
                <strong>
                  {selected.courseCode
                    ? `${selected.courseCode}-${selected.sectionCode}${selected.courseName ? ` · ${selected.courseName}` : ''}`
                    : 'No aplica'}
                </strong>
              </div>
            </div>

            <section className="request-detail__card" aria-label="Motivo de la solicitud">
              <header className="request-detail__card-head">
                <span className="request-detail__label">
                  <MessageSquareText size={12} aria-hidden="true" /> Motivo del estudiante
                </span>
              </header>
              <p className="request-detail__text">{selected.reason}</p>
            </section>

            {selected.status === 'PENDIENTE' ? (
              <form className="modal-form" onSubmit={resolve}>
                {error && (
                  <div className="form-error-banner" role="alert">
                    <AlertCircle size={15} />
                    <span>{error}</span>
                  </div>
                )}
                <div className="field">
                  <span className="field-label">
                    Resolución <span className="field-required" aria-hidden="true">*</span>
                  </span>
                  <div className="request-decision-group" role="radiogroup" aria-label="Decisión sobre la solicitud">
                    <button
                      type="button"
                      role="radio"
                      aria-checked={resolutionStatus === 'APROBADA'}
                      className={`request-decision-btn is-approve${resolutionStatus === 'APROBADA' ? ' is-selected' : ''}`}
                      onClick={() => {
                        setResolutionStatus('APROBADA');
                        setError(null);
                        setTargetSectionError(null);
                      }}
                    >
                      <CheckCircle2 size={16} aria-hidden="true" />
                      <span>
                        <strong>Aprobar</strong>
                        <small>Autoriza el trámite</small>
                      </span>
                    </button>
                    <button
                      type="button"
                      role="radio"
                      aria-checked={resolutionStatus === 'RECHAZADA'}
                      className={`request-decision-btn is-reject${resolutionStatus === 'RECHAZADA' ? ' is-selected' : ''}`}
                      onClick={() => {
                        setResolutionStatus('RECHAZADA');
                        setError(null);
                        setTargetSectionError(null);
                      }}
                    >
                      <XCircle size={16} aria-hidden="true" />
                      <span>
                        <strong>Rechazar</strong>
                        <small>Requiere motivo</small>
                      </span>
                    </button>
                  </div>
                </div>

                {selected.type === 'RETIRO_CURSO' && (
                  <div className="section-callout is-warning" role="status">
                    Al aprobar, la matrícula del curso pasará a RETIRADO.
                  </div>
                )}

                {requiresTargetSection && (
                  <FormField
                    label="Sección destino"
                    htmlFor="request-target-section"
                    required
                    error={targetSectionError ?? undefined}
                    hint={
                      !sectionsLoading && !sectionsError && targetSections.length > 0
                        ? 'Solo se muestran secciones activas del mismo periodo, excluyendo la sección actual.'
                        : undefined
                    }
                  >
                    {sectionsLoading ? (
                      <p className="field-hint">Cargando secciones disponibles...</p>
                    ) : sectionsError ? (
                      <div className="form-error-banner" role="alert">
                        <AlertCircle size={15} />
                        <span>{sectionsError}</span>
                        <Button
                          type="button"
                          size="sm"
                          variant="secondary"
                          onClick={() => void loadSections()}
                        >
                          Reintentar
                        </Button>
                      </div>
                    ) : targetSections.length === 0 ? (
                      <div className="section-callout is-warning" role="alert">
                        No hay secciones alternativas activas para este curso y periodo.
                        No es posible aprobar el cambio mientras no exista una sección destino.
                      </div>
                    ) : (
                      <Select
                        id="request-target-section"
                        style={academicInputStyle}
                        value={targetSectionId}
                        invalid={Boolean(targetSectionError)}
                        onChange={(event) => {
                          setTargetSectionId(event.target.value);
                          if (targetSectionError) setTargetSectionError(null);
                        }}
                      >
                        <option value="">— Selecciona una sección —</option>
                        {targetSections.map((section) => (
                          <option key={section.id} value={section.id}>
                            {formatTargetSectionOption(section)}
                          </option>
                        ))}
                      </Select>
                    )}
                  </FormField>
                )}

                <FormField
                  label="Respuesta para el estudiante"
                  htmlFor="request-resolution-response"
                  required={resolutionStatus === 'RECHAZADA'}
                  optional={resolutionStatus !== 'RECHAZADA'}
                  valid={response.trim().length > 0}
                  hint={`${response.length}/1000 caracteres`}
                >
                  <textarea
                    id="request-resolution-response"
                    style={{ ...academicInputStyle, minHeight: '100px', resize: 'vertical' }}
                    value={response}
                    onChange={(event) => {
                      setResponse(event.target.value);
                      if (error) setError(null);
                    }}
                    maxLength={1000}
                    rows={4}
                    placeholder="Explica la decisión o los pasos a seguir."
                  />
                </FormField>

                <div className="modal-form-footer">
                  <Button type="button" variant="secondary" onClick={() => setSelected(null)}>
                    Cancelar
                  </Button>
                  <Button
                    type="submit"
                    variant={resolutionStatus === 'APROBADA' ? 'primary' : 'danger'}
                    isLoading={saving}
                    disabled={targetSectionBlocked}
                    leftIcon={resolutionStatus === 'APROBADA'
                      ? <CheckCircle2 size={15} />
                      : <XCircle size={15} />}
                  >
                    {resolutionStatus === 'APROBADA' ? 'Confirmar aprobación' : 'Confirmar rechazo'}
                  </Button>
                </div>
              </form>
            ) : (
              <>
                <section
                  className={`request-detail__card request-detail__card--resolution is-${
                    STATUS_VARIANTS[selected.status as keyof typeof STATUS_VARIANTS] ?? 'outline'
                  }`}
                  aria-label="Respuesta registrada"
                >
                  <header className="request-detail__card-head">
                    <span className="request-detail__label">
                      <UserCheck size={12} aria-hidden="true" /> Respuesta administrativa
                    </span>
                    {selected.resolvedBy && (
                      <span className="request-detail__resolver">{selected.resolvedBy}</span>
                    )}
                  </header>
                  <p className="request-detail__text">
                    {selected.response || 'Sin respuesta registrada.'}
                  </p>
                  {selected.targetSectionCode && (
                    <p className="request-detail__text">
                      <strong>Sección destino:</strong> {selected.targetSectionCode}
                    </p>
                  )}
                </section>
                <div className="modal-form-footer">
                  <Button type="button" variant="secondary" onClick={() => setSelected(null)}>
                    Cerrar
                  </Button>
                </div>
              </>
            )}
          </div>
        </Modal>
      )}
    </div>
  );
};
