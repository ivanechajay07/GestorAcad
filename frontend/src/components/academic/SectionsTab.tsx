import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { Select } from '../ui/Select';
import { Badge } from '../ui/Badge';
import { Button } from '../ui/Button';
import {
  DataTable,
  type ActiveFilterChip,
  type DataTableColumn,
  type DataTableSort,
} from '../ui/DataTable';
import { LoadingSpinner } from '../ui/LoadingSpinner';
import { SectionHeader } from '../ui/SectionHeader';
import { FormSummary } from '../ui/FormSummary';
import { Pagination } from '../ui/Pagination';
import { Toolbar } from '../ui/Toolbar';
import { useAuth } from '../../contexts/AuthContext';
import { useConfirm } from '../../contexts/ConfirmContext';
import { useToast } from '../../contexts/ToastContext';
import { academicService } from '../../services/academicService';
import type {
  AcademicPeriodDto,
  CourseDto,
  CourseEligibilityDto,
  SectionDto,
} from '../../services/academicService';
import { teacherService } from '../../services/teacherService';
import type { TeacherDto } from '../../services/teacherService';
import {
  AcademicField,
  AcademicFormError,
  AcademicModal,
  academicErrMsg,
  academicInputStyle,
} from './AcademicUi';
import { SectionScheduleModal } from './SectionScheduleModal';
import {
  BookOpen,
  CalendarClock,
  CalendarDays,
  Clock,
  DoorOpen,
  Grid3X3,
  Hash,
  Pencil,
  Plus,
  RefreshCw,
  Search,
  Trash2,
  UserRound,
  Users,
} from 'lucide-react';

const emptySection = (): SectionDto => ({
  periodId: 0,
  courseId: 0,
  teacherId: undefined,
  code: 'A',
  capacity: 30,
  shift: 'MAÑANA',
  classroom: '',
  schedule: '',
});

export const SectionsTab: React.FC = () => {
  const { hasPermission } = useAuth();
  const { confirm } = useConfirm();
  const toast = useToast();

  const canCreate = hasPermission('SECCION_CREATE');
  const canEdit = hasPermission('SECCION_EDIT');
  const canDelete = hasPermission('SECCION_DELETE');

  const [sections, setSections] = useState<SectionDto[]>([]);
  const [periods, setPeriods] = useState<AcademicPeriodDto[]>([]);
  const [courses, setCourses] = useState<CourseDto[]>([]);
  const [teachers, setTeachers] = useState<TeacherDto[]>([]);
  const [loading, setLoading] = useState(true);

  const [modalOpen, setModalOpen] = useState(false);
  const [form, setForm] = useState<SectionDto>(emptySection());
  const [formSnapshot, setFormSnapshot] = useState('');
  const [sectionQuery, setSectionQuery] = useState('');
  const [periodFilter, setPeriodFilter] = useState<string>('ALL');
  const [sectionSort, setSectionSort] = useState<DataTableSort | null>({ key: 'course', direction: 'asc' });
  const [sectionPage, setSectionPage] = useState(1);
  const [sectionPageSize, setSectionPageSize] = useState(10);
  const [scheduleSection, setScheduleSection] = useState<SectionDto | null>(null);
  const [eligibility, setEligibility] = useState<CourseEligibilityDto | null>(null);
  const [eligibilityLoading, setEligibilityLoading] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const reload = useCallback(async () => {
    setLoading(true);
    const tasks: Promise<unknown>[] = [academicService.getSections().then((res) => setSections(res.data))];
    if (hasPermission('PERIODO_VIEW')) {
      tasks.push(academicService.getPeriods().then((res) => setPeriods(res.data)));
    }
    if (hasPermission('CURSO_VIEW')) {
      tasks.push(academicService.getCourses().then((res) => setCourses(res.data)));
    }
    if (hasPermission('DOCENTE_VIEW')) {
      tasks.push(teacherService.getActiveTeachers().then((res) => setTeachers(res.data)));
    }
    try {
      const results = await Promise.allSettled(tasks);
      const failed = results.find((r) => r.status === 'rejected');
      if (failed && failed.status === 'rejected') {
        toast.error(academicErrMsg(failed.reason, 'No se pudieron cargar las secciones'));
      }
    } finally {
      setLoading(false);
    }
  }, [hasPermission, toast]);

  useEffect(() => {
    reload();
  }, [reload]);

  useEffect(() => {
    if (!modalOpen || !form.courseId) {
      setEligibility(null);
      return;
    }
    let active = true;
    setEligibilityLoading(true);
    academicService
      .getEligibleTeachers(form.courseId)
      .then((response) => {
        if (active) setEligibility(response.data);
      })
      .catch(() => {
        if (active) setEligibility(null);
      })
      .finally(() => {
        if (active) setEligibilityLoading(false);
      });
    return () => {
      active = false;
    };
  }, [modalOpen, form.courseId]);

  const selectedEligibility = eligibility?.teachers.find(
    (teacher) => teacher.id === form.teacherId
  );
  const selectedMismatch = Boolean(
    selectedEligibility
      && selectedEligibility.matchType === 'NINGUNA'
      && eligibility?.courseType?.toUpperCase() === 'ESPECIFICO'
  );

  const openModal = (section?: SectionDto) => {
    setFormError(null);
    const next = section ? { ...section } : emptySection();
    setForm(next);
    setFormSnapshot(JSON.stringify(next));
    setModalOpen(true);
  };

  const handleSave = async (event: React.FormEvent) => {
    event.preventDefault();
    setIsSubmitting(true);
    setFormError(null);
    try {
      const payload: SectionDto = {
        ...form,
        teacherId: form.teacherId || undefined,
      };
      if (form.id) {
        await academicService.updateSection(form.id, payload);
      } else {
        await academicService.createSection(payload);
      }
      setModalOpen(false);
      toast.success(form.id ? 'Sección actualizada correctamente.' : 'Sección registrada correctamente.');
      await reload();
    } catch (err) {
      setFormError(academicErrMsg(err, 'No se pudo guardar la sección'));
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleDelete = async (section: SectionDto) => {
    if (!section.id) return;
    const ok = await confirm({
      title: 'Desactivar sección',
      message: `¿Desactivar la sección ${section.courseCode}-${section.code}? No debe tener matrículas activas.`,
      confirmLabel: 'Desactivar',
      variant: 'danger',
    });
    if (!ok) return;
    try {
      await academicService.deleteSection(section.id);
      toast.success('Sección desactivada.');
      await reload();
    } catch (err) {
      toast.error(academicErrMsg(err, 'No se pudo desactivar la sección'));
    }
  };

  const sectionPeriodOptions = useMemo(
    () => Array.from(new Set(sections.map((s) => s.periodCode).filter(Boolean) as string[])).sort((a, b) => b.localeCompare(a, 'es')),
    [sections],
  );

  const visibleSections = useMemo(() => {
    const term = sectionQuery.trim().toLocaleLowerCase();
    const list = sections.filter((section) => {
      if (periodFilter !== 'ALL' && section.periodCode !== periodFilter) return false;
      if (!term) return true;
      return `${section.periodCode ?? ''} ${section.courseCode ?? ''} ${section.courseName ?? ''} ${section.code} ${section.teacherName ?? ''}`
        .toLocaleLowerCase()
        .includes(term);
    });
    const activeSort = sectionSort ?? { key: 'course', direction: 'asc' };
    const factor = activeSort.direction === 'asc' ? 1 : -1;
    return [...list].sort((a, b) => {
      switch (activeSort.key) {
        case 'periodCode':
          return (a.periodCode ?? '').localeCompare(b.periodCode ?? '', 'es') * factor;
        case 'code':
          return a.code.localeCompare(b.code, 'es') * factor;
        case 'teacherName':
          return (a.teacherName ?? '').localeCompare(b.teacherName ?? '', 'es') * factor;
        case 'capacity':
          return ((a.capacity ?? 0) - (b.capacity ?? 0)) * factor;
        case 'active':
          return ((a.active === false ? 0 : 1) - (b.active === false ? 0 : 1)) * factor;
        case 'course':
        default:
          return (`${a.courseCode ?? ''} ${a.courseName ?? ''}`).localeCompare(`${b.courseCode ?? ''} ${b.courseName ?? ''}`, 'es') * factor;
      }
    });
  }, [sections, sectionQuery, periodFilter, sectionSort]);

  const sectionTotalPages = Math.max(1, Math.ceil(visibleSections.length / sectionPageSize));
  const safeSectionPage = Math.min(sectionPage, sectionTotalPages);
  const pagedSections = useMemo(
    () => visibleSections.slice((safeSectionPage - 1) * sectionPageSize, safeSectionPage * sectionPageSize),
    [visibleSections, safeSectionPage, sectionPageSize]
  );

  useEffect(() => {
    setSectionPage(1);
  }, [sectionQuery, periodFilter, sectionSort]);

  const activeFilters = useMemo<ActiveFilterChip[]>(() => {
    const chips: ActiveFilterChip[] = [];
    if (sectionQuery.trim()) {
      chips.push({
        key: 'query',
        label: 'Búsqueda',
        value: sectionQuery.trim(),
        onRemove: () => setSectionQuery(''),
      });
    }
    if (periodFilter !== 'ALL') {
      chips.push({
        key: 'period',
        label: 'Periodo',
        value: periodFilter,
        onRemove: () => setPeriodFilter('ALL'),
      });
    }
    return chips;
  }, [sectionQuery, periodFilter]);

  const modalDirty = modalOpen && JSON.stringify(form) !== formSnapshot;

  if (loading) {
    return <LoadingSpinner message="Consultando secciones..." />;
  }

  return (
    <div className="glass-panel" style={{ padding: '18px' }}>
      <SectionHeader
        compact
        icon={<Grid3X3 size={18} />}
        eyebrow="Oferta académica"
        title={`Secciones (${visibleSections.length})`}
        description="Periodo, curso, docente, cupo y horario por sección."
        aside={
          <>
            <Button variant="secondary" size="sm" onClick={reload} leftIcon={<RefreshCw size={15} />}>Actualizar</Button>
            {canCreate && <Button size="sm" onClick={() => openModal()} leftIcon={<Plus size={15} />}>Nueva Sección</Button>}
          </>
        }
      />

      <Toolbar>
        <div className="search-box">
          <Search size={15} color="var(--text-muted)" aria-hidden="true" />
          <input
            type="search"
            value={sectionQuery}
            onChange={(e) => setSectionQuery(e.target.value)}
            placeholder="Buscar curso, sección o docente..."
            aria-label="Buscar secciones"
          />
        </div>
        <Select
          style={{ ...academicInputStyle, width: 'auto' }}
          aria-label="Filtrar secciones por periodo"
          value={periodFilter}
          onChange={(e) => setPeriodFilter(e.target.value)}
        >
          <option value="ALL">Todos los periodos</option>
          {sectionPeriodOptions.map((code) => (
            <option key={code} value={code}>{code}</option>
          ))}
        </Select>
        {(sectionQuery || periodFilter !== 'ALL') && (
          <Button
            size="sm"
            variant="ghost"
            onClick={() => {
              setSectionQuery('');
              setPeriodFilter('ALL');
            }}
          >
            Limpiar filtros
          </Button>
        )}
      </Toolbar>

      <DataTable
        rows={pagedSections}
        rowKey={(section) => section.id ?? `${section.courseId}-${section.code}`}
        sort={sectionSort}
        onSortChange={setSectionSort}
        onRowClick={canEdit ? (section) => openModal(section) : undefined}
        activeFilters={activeFilters}
        onClearAllFilters={() => {
          setSectionQuery('');
          setPeriodFilter('ALL');
        }}
        emptyIcon={<Grid3X3 size={22} />}
        emptyTitle={sections.length === 0 ? 'Sin secciones registradas' : 'Sin secciones con esos filtros'}
        emptyDescription={
          sections.length === 0
            ? 'Crea la primera sección para asignar docentes, horarios y cupos.'
            : 'Ajusta el periodo o término de búsqueda.'
        }
        emptyAction={
          activeFilters.length > 0 ? (
            <Button
              variant="secondary"
              size="sm"
              onClick={() => {
                setSectionQuery('');
                setPeriodFilter('ALL');
              }}
            >
              Limpiar filtros
            </Button>
          ) : undefined
        }
        columns={[
          {
            key: 'periodCode',
            label: 'Periodo',
            sortable: true,
            sortBy: 'periodCode',
            className: 'cell-mono',
            render: (section) => section.periodCode,
          },
          {
            key: 'course',
            label: 'Curso',
            sortable: true,
            sortBy: 'course',
            render: (section) => <><span className="cell-mono">{section.courseCode}</span> · {section.courseName}</>,
          },
          {
            key: 'code',
            label: 'Sección',
            sortable: true,
            sortBy: 'code',
            render: (section) => section.code,
          },
          {
            key: 'teacherName',
            label: 'Docente',
            sortable: true,
            sortBy: 'teacherName',
            render: (section) => section.teacherName ?? 'Sin asignar',
          },
          {
            key: 'capacity',
            label: 'Cupo',
            sortable: true,
            sortBy: 'capacity',
            className: 'cell-nowrap',
            render: (section) => `${section.enrolledCount ?? 0} / ${section.capacity}`,
          },
          {
            key: 'schedule',
            label: 'Horario',
            className: 'cell-nowrap',
            render: (section) => (
              <button
                type="button"
                className={`schedule-cell${section.schedule ? '' : ' is-empty'}`}
                title={section.schedule ? 'Ver o editar horario' : 'Agregar horario'}
                aria-label={
                  section.schedule
                    ? `Horario de ${section.courseCode}-${section.code}: ${section.schedule}`
                    : `Agregar horario a ${section.courseCode}-${section.code}`
                }
                onClick={(event) => {
                  event.stopPropagation();
                  setScheduleSection(section);
                }}
              >
                <CalendarClock size={13} aria-hidden="true" />
                <span>{section.schedule || 'Agregar horario'}</span>
              </button>
            ),
          },
          {
            key: 'active',
            label: 'Estado',
            sortable: true,
            sortBy: 'active',
            render: (section) => (
              <Badge variant={section.active === false ? 'danger' : 'success'} size="sm" dot>
                {section.active === false ? 'Inactiva' : 'Activa'}
              </Badge>
            ),
          },
          {
            key: 'actions',
            label: 'Acciones',
            align: 'center',
            className: 'cell-nowrap',
            render: (section) => (
              <div className="action-group" style={{ justifyContent: 'center' }}>
                {canEdit && (
                  <button type="button" className="action-btn primary" title="Horario" aria-label={`Horario de ${section.code}`} onClick={() => setScheduleSection(section)}>
                    <CalendarClock size={15} />
                  </button>
                )}
                {canEdit && (
                  <button type="button" className="action-btn primary" title="Editar" aria-label={`Editar ${section.code}`} onClick={() => openModal(section)}>
                    <Pencil size={15} />
                  </button>
                )}
                {canDelete && section.active !== false && (
                  <button type="button" className="action-btn danger" title="Desactivar" aria-label={`Desactivar ${section.code}`} onClick={() => handleDelete(section)}>
                    <Trash2 size={15} />
                  </button>
                )}
              </div>
            ),
          },
        ] satisfies DataTableColumn<SectionDto>[]}
      />

      <Pagination
        page={safeSectionPage}
        pageSize={sectionPageSize}
        total={visibleSections.length}
        itemLabel="secciones"
        onChange={setSectionPage}
        onPageSizeChange={(nextSize) => {
          setSectionPageSize(nextSize);
          setSectionPage(1);
        }}
      />

      {modalOpen && (
        <AcademicModal
          title={form.id ? 'Editar Sección' : 'Registrar Sección'}
          subtitle="Oferta académica por periodo, curso y docente."
          icon={<Grid3X3 size={20} color="var(--accent-cyan)" />}
          maxWidth="720px"
          isDirty={modalDirty}
          onClose={() => setModalOpen(false)}
        >
          <AcademicFormError message={formError} />
          <form onSubmit={handleSave} className="modal-form">
            <FormSummary
              icon={<Grid3X3 size={18} />}
              title={courses.find((course) => course.id === form.courseId)?.name || 'Nueva sección'}
              subtitle={`Sección ${form.code.trim() || '—'} · ${periods.find((period) => period.id === form.periodId)?.code || 'Periodo por definir'}`}
              meta={[
                teachers.find((teacher) => teacher.id === form.teacherId)?.firstName
                  ? `${teachers.find((teacher) => teacher.id === form.teacherId)?.firstName} ${teachers.find((teacher) => teacher.id === form.teacherId)?.lastName}`
                  : 'Docente sin asignar',
                form.capacity ? `Cupo ${form.capacity}` : 'Cupo por definir',
              ]}
              progress={Math.round(([form.periodId, form.courseId, form.code, form.capacity].filter((value) => String(value ?? '').trim() && value !== 0).length / 4) * 100)}
              progressLabel="4 campos clave"
            />
            <div className="form-section">Oferta académica</div>
            <div className="modal-field-grid">
              <AcademicField label="Periodo" icon={<CalendarDays size={13} />} required valid={Boolean(form.periodId)}>
                <Select style={academicInputStyle} required value={form.periodId || ''} onChange={(e) => setForm({ ...form, periodId: Number(e.target.value) })}>
                  <option value="">— Seleccione —</option>
                  {periods.filter((p) => p.active !== false || p.id === form.periodId).map((p) => (
                    <option key={p.id} value={p.id}>{p.code} · {p.name}</option>
                  ))}
                </Select>
              </AcademicField>
              <AcademicField label="Curso" icon={<BookOpen size={13} />} required valid={Boolean(form.courseId)}>
                <Select style={academicInputStyle} required value={form.courseId || ''} onChange={(e) => setForm({ ...form, courseId: Number(e.target.value) })}>
                  <option value="">— Seleccione —</option>
                  {courses.filter((c) => c.active !== false || c.id === form.courseId).map((c) => (
                    <option key={c.id} value={c.id}>{c.code} · {c.name}</option>
                  ))}
                </Select>
                {eligibilityLoading && <span className="field-hint">Buscando docentes del área…</span>}
                {!eligibilityLoading && eligibility && eligibility.hasCurriculum && (
                  <span className="field-hint">
                    Curso ofertado en: {eligibility.faculties.join(', ')}
                  </span>
                )}
                {!eligibilityLoading && eligibility && !eligibility.hasCurriculum && (
                  <span className="field-hint">
                    El curso no está en una malla activa; se muestran todos los docentes.
                  </span>
                )}
              </AcademicField>
              <AcademicField label="Docente" icon={<UserRound size={13} />} optional valid={Boolean(form.teacherId)}>
                <Select style={academicInputStyle} value={form.teacherId ?? ''} onChange={(e) => setForm({ ...form, teacherId: e.target.value ? Number(e.target.value) : undefined })}>
                  <option value="">— Sin asignar —</option>
                  {eligibility ? (
                    <>
                      {([
                        ['FACULTAD', 'Coincide por facultad'],
                        ['ESPECIALIDAD', 'Coincide por especialidad'],
                        ['NINGUNA', 'Otras áreas (requiere revisión)'],
                        ['SIN_MALLA', 'Cursos sin malla'],
                      ] as const).map(([matchType, label]) => {
                        const group = eligibility.teachers.filter((teacher) => teacher.matchType === matchType);
                        if (group.length === 0) return null;
                        return (
                          <optgroup key={matchType} label={label}>
                            {group.map((teacher) => (
                              <option key={teacher.id} value={teacher.id}>
                                {teacher.fullName}
                                {teacher.facultyName ? ` · ${teacher.facultyName}` : ''}
                                {teacher.mainSpecialty ? ` · ${teacher.mainSpecialty}` : ''}
                              </option>
                            ))}
                          </optgroup>
                        );
                      })}
                    </>
                  ) : (
                    teachers.map((teacher) => (
                      <option key={teacher.id} value={teacher.id}>
                        {teacher.firstName} {teacher.lastName}
                      </option>
                    ))
                  )}
                </Select>
                {selectedMismatch && (
                  <span className="field-hint field-hint--warning">
                    Este docente no coincide con la facultad del curso. El backend rechazará la
                    asignación si el curso es específico; elige un docente del área.
                  </span>
                )}
              </AcademicField>
              <AcademicField label="Código de sección" icon={<Hash size={13} />} required valid={form.code.trim().length > 0}>
                <input style={academicInputStyle} required value={form.code} onChange={(e) => setForm({ ...form, code: e.target.value })} placeholder="Ej. A" />
              </AcademicField>
            </div>

            <div className="form-section">Capacidad y modalidad</div>
            <div className="modal-field-grid">
              <AcademicField label="Capacidad" icon={<Users size={13} />} required valid={form.capacity >= 1 && form.capacity <= 200}>
                <input style={academicInputStyle} type="number" min={1} max={200} required value={form.capacity} onChange={(e) => setForm({ ...form, capacity: Number(e.target.value) })} placeholder="Ej. 30" />
              </AcademicField>
              <AcademicField label="Turno" icon={<Clock size={13} />} optional valid={Boolean(form.shift?.trim())}>
                <input style={academicInputStyle} value={form.shift ?? ''} onChange={(e) => setForm({ ...form, shift: e.target.value })} placeholder="Ej. MAÑANA" />
              </AcademicField>
              <AcademicField label="Aula" icon={<DoorOpen size={13} />} optional valid={Boolean(form.classroom?.trim())}>
                <input style={academicInputStyle} value={form.classroom ?? ''} onChange={(e) => setForm({ ...form, classroom: e.target.value })} placeholder="Ej. Aula 204" />
              </AcademicField>
            </div>
            <p className="field-hint">
              Los bloques de día y hora se administran desde el botón <strong>Horario</strong> de la tabla.
            </p>
            <div className="modal-form-footer">
              <Button type="button" variant="secondary" onClick={() => setModalOpen(false)}>Cancelar</Button>
              <Button type="submit" variant="primary" isLoading={isSubmitting}>{form.id ? 'Guardar cambios' : 'Registrar sección'}</Button>
            </div>
          </form>
        </AcademicModal>
      )}

      {scheduleSection && (
        <SectionScheduleModal
          section={scheduleSection}
          onClose={() => setScheduleSection(null)}
          onChanged={reload}
        />
      )}
    </div>
  );
};
