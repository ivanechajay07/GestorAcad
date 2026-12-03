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
import { EmptyState } from '../ui/EmptyState';
import { SectionHeader } from '../ui/SectionHeader';
import { FormSummary } from '../ui/FormSummary';
import { Pagination } from '../ui/Pagination';
import { Toolbar } from '../ui/Toolbar';
import { useAuth } from '../../contexts/AuthContext';
import { useConfirm } from '../../contexts/ConfirmContext';
import { useToast } from '../../contexts/ToastContext';
import { academicService } from '../../services/academicService';
import type { CourseDto, PlanCourseDto, StudyPlanDto } from '../../services/academicService';
import { universityService } from '../../services/universityService';
import type { CareerDto } from '../../services/universityService';
import {
  AcademicField,
  AcademicFormError,
  AcademicModal,
  academicErrMsg,
  academicInputStyle,
} from './AcademicUi';
import {
  AlignLeft,
  BookOpen,
  CalendarDays,
  ClipboardList,
  FileText,
  GraduationCap,
  Hash,
  Pencil,
  Plus,
  RefreshCw,
  Search,
  Trash2,
} from 'lucide-react';

const CURRENT_YEAR = new Date().getFullYear();

const emptyPlan = (): StudyPlanDto => ({
  careerId: 0,
  code: '',
  name: '',
  year: CURRENT_YEAR,
  description: '',
});

export const StudyPlansTab: React.FC = () => {
  const { hasPermission } = useAuth();
  const { confirm } = useConfirm();
  const toast = useToast();

  const canCreate = hasPermission('PLAN_CREATE');
  const canEdit = hasPermission('PLAN_EDIT');
  const canDelete = hasPermission('PLAN_DELETE');

  const [plans, setPlans] = useState<StudyPlanDto[]>([]);
  const [careers, setCareers] = useState<CareerDto[]>([]);
  const [courses, setCourses] = useState<CourseDto[]>([]);
  const [loading, setLoading] = useState(true);

  const [planModal, setPlanModal] = useState(false);
  const [planForm, setPlanForm] = useState<StudyPlanDto>(emptyPlan());
  const [planSnapshot, setPlanSnapshot] = useState('');
  const [planQuery, setPlanQuery] = useState('');
  const [planSort, setPlanSort] = useState<DataTableSort | null>({ key: 'code', direction: 'asc' });
  const [planPage, setPlanPage] = useState(1);
  const [planPageSize, setPlanPageSize] = useState(8);
  const [formError, setFormError] = useState<string | null>(null);
  const [isSubmitting, setIsSubmitting] = useState(false);

  const [selectedPlan, setSelectedPlan] = useState<StudyPlanDto | null>(null);
  const [planCourses, setPlanCourses] = useState<PlanCourseDto[]>([]);
  const [mallaLoading, setMallaLoading] = useState(false);
  const [courseToAdd, setCourseToAdd] = useState<number>(0);
  const [cycleToAdd, setCycleToAdd] = useState(1);
  const [mandatoryToAdd, setMandatoryToAdd] = useState(true);

  const reload = useCallback(async () => {
    setLoading(true);
    const tasks: Promise<unknown>[] = [academicService.getPlans().then((res) => setPlans(res.data))];
    if (hasPermission('CARRERA_VIEW')) {
      tasks.push(universityService.getCareers().then((res) => setCareers(res.data)));
    }
    if (hasPermission('CURSO_VIEW')) {
      tasks.push(academicService.getCourses().then((res) => setCourses(res.data)));
    }
    try {
      const results = await Promise.allSettled(tasks);
      const failed = results.find((r) => r.status === 'rejected');
      if (failed && failed.status === 'rejected') {
        toast.error(academicErrMsg(failed.reason, 'No se pudieron cargar los planes de estudio'));
      }
    } finally {
      setLoading(false);
    }
  }, [hasPermission, toast]);

  useEffect(() => {
    reload();
  }, [reload]);

  const availableCourses = useMemo(
    () => courses.filter((c) => c.active !== false && !planCourses.some((pc) => pc.courseId === c.id)),
    [courses, planCourses]
  );

  const openPlanModal = (plan?: StudyPlanDto) => {
    setFormError(null);
    const next = plan ? { ...plan } : emptyPlan();
    setPlanForm(next);
    setPlanSnapshot(JSON.stringify(next));
    setPlanModal(true);
  };

  const handleSavePlan = async (event: React.FormEvent) => {
    event.preventDefault();
    setIsSubmitting(true);
    setFormError(null);
    try {
      if (planForm.id) {
        await academicService.updatePlan(planForm.id, planForm);
      } else {
        await academicService.createPlan(planForm);
      }
      setPlanModal(false);
      toast.success(planForm.id ? 'Plan actualizado correctamente.' : 'Plan registrado correctamente.');
      await reload();
    } catch (err) {
      setFormError(academicErrMsg(err, 'No se pudo guardar el plan'));
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleDelete = async (plan: StudyPlanDto) => {
    if (!plan.id) return;
    const ok = await confirm({
      title: 'Desactivar plan de estudios',
      message: `¿Desactivar el plan ${plan.code}? La malla dejará de estar disponible para nuevas secciones.`,
      confirmLabel: 'Desactivar',
      variant: 'danger',
    });
    if (!ok) return;
    try {
      await academicService.deletePlan(plan.id);
      toast.success('Plan desactivado.');
      await reload();
    } catch (err) {
      toast.error(academicErrMsg(err, 'No se pudo desactivar el plan'));
    }
  };

  const openMalla = async (plan: StudyPlanDto) => {
    if (!plan.id) return;
    setSelectedPlan(plan);
    setMallaLoading(true);
    setCourseToAdd(0);
    setCycleToAdd(1);
    setMandatoryToAdd(true);
    try {
      const res = await academicService.getPlanCourses(plan.id);
      setPlanCourses(res.data);
    } catch (err) {
      toast.error(academicErrMsg(err, 'No se pudo cargar la malla curricular'));
      setPlanCourses([]);
    } finally {
      setMallaLoading(false);
    }
  };

  const refreshMalla = async () => {
    if (!selectedPlan?.id) return;
    const res = await academicService.getPlanCourses(selectedPlan.id);
    setPlanCourses(res.data);
    await reload();
  };

  const handleAddCourse = async (event: React.FormEvent) => {
    event.preventDefault();
    if (!selectedPlan?.id || !courseToAdd) return;
    try {
      await academicService.addPlanCourse(selectedPlan.id, {
        courseId: courseToAdd,
        cycle: cycleToAdd,
        mandatory: mandatoryToAdd,
      });
      toast.success('Curso agregado a la malla.');
      setCourseToAdd(0);
      await refreshMalla();
    } catch (err) {
      toast.error(academicErrMsg(err, 'No se pudo agregar el curso'));
    }
  };

  const handleRemoveCourse = async (planCourse: PlanCourseDto) => {
    if (!selectedPlan?.id || !planCourse.id) return;
    const ok = await confirm({
      title: 'Retirar curso de la malla',
      message: `¿Retirar ${planCourse.courseCode} del plan ${selectedPlan.code}?`,
      confirmLabel: 'Retirar',
      variant: 'danger',
    });
    if (!ok) return;
    try {
      await academicService.removePlanCourse(selectedPlan.id, planCourse.id);
      toast.success('Curso retirado de la malla.');
      await refreshMalla();
    } catch (err) {
      toast.error(academicErrMsg(err, 'No se pudo retirar el curso'));
    }
  };

  const visiblePlans = useMemo(() => {
    const term = planQuery.trim().toLocaleLowerCase();
    const list = plans.filter((plan) => {
      if (!term) return true;
      return `${plan.code} ${plan.name} ${plan.careerName ?? ''} ${plan.year}`
        .toLocaleLowerCase()
        .includes(term);
    });
    const activeSort = planSort ?? { key: 'code', direction: 'asc' };
    const factor = activeSort.direction === 'asc' ? 1 : -1;
    return [...list].sort((a, b) => {
      switch (activeSort.key) {
        case 'name':
          return a.name.localeCompare(b.name, 'es') * factor;
        case 'careerName':
          return (a.careerName ?? '').localeCompare(b.careerName ?? '', 'es') * factor;
        case 'year':
          return (a.year - b.year) * factor;
        case 'courseCount':
          return ((a.courseCount ?? 0) - (b.courseCount ?? 0)) * factor;
        case 'totalCredits':
          return ((a.totalCredits ?? 0) - (b.totalCredits ?? 0)) * factor;
        case 'active':
          return ((a.active === false ? 0 : 1) - (b.active === false ? 0 : 1)) * factor;
        case 'code':
        default:
          return a.code.localeCompare(b.code, 'es') * factor;
      }
    });
  }, [plans, planQuery, planSort]);

  const planTotalPages = Math.max(1, Math.ceil(visiblePlans.length / planPageSize));
  const safePlanPage = Math.min(planPage, planTotalPages);
  const pagedPlans = useMemo(
    () => visiblePlans.slice((safePlanPage - 1) * planPageSize, safePlanPage * planPageSize),
    [visiblePlans, safePlanPage, planPageSize]
  );

  useEffect(() => {
    setPlanPage(1);
  }, [planQuery, planSort]);

  const planFilters = useMemo<ActiveFilterChip[]>(() => {
    if (!planQuery.trim()) return [];
    return [
      {
        key: 'query',
        label: 'Búsqueda',
        value: planQuery.trim(),
        onRemove: () => setPlanQuery(''),
      },
    ];
  }, [planQuery]);

  const planModalDirty = planModal && JSON.stringify(planForm) !== planSnapshot;

  if (loading) {
    return <LoadingSpinner message="Consultando planes de estudio..." />;
  }

  return (
    <div className="glass-panel" style={{ padding: '18px' }}>
      <SectionHeader
        compact
        icon={<ClipboardList size={18} />}
        eyebrow="Currículo"
        title={`Planes de estudio (${visiblePlans.length})`}
        description="Malla curricular, cursos y créditos por carrera."
        aside={
          <>
            <Button variant="secondary" size="sm" onClick={reload} leftIcon={<RefreshCw size={15} />}>Actualizar</Button>
            {canCreate && <Button size="sm" onClick={() => openPlanModal()} leftIcon={<Plus size={15} />}>Nuevo Plan</Button>}
          </>
        }
      />

      <Toolbar>
        <div className="search-box">
          <Search size={15} color="var(--text-muted)" aria-hidden="true" />
          <input
            type="search"
            value={planQuery}
            onChange={(e) => setPlanQuery(e.target.value)}
            placeholder="Buscar código, plan o carrera..."
            aria-label="Buscar planes de estudio"
          />
        </div>
        {planQuery && (
          <Button size="sm" variant="ghost" onClick={() => setPlanQuery('')}>
            Limpiar filtros
          </Button>
        )}
      </Toolbar>

      <DataTable
        rows={pagedPlans}
        rowKey={(plan) => plan.id ?? plan.code}
        sort={planSort}
        onSortChange={setPlanSort}
        onRowClick={(plan) => openMalla(plan)}
        activeRowKey={selectedPlan?.id ?? null}
        activeFilters={planFilters}
        onClearAllFilters={() => setPlanQuery('')}
        emptyIcon={<ClipboardList size={22} />}
        emptyTitle={plans.length === 0 ? 'Sin planes de estudio' : 'Sin planes para la búsqueda'}
        emptyDescription={
          plans.length === 0
            ? 'Crea el primer plan para organizar los cursos y créditos de una carrera.'
            : 'Prueba con otro código, nombre o carrera.'
        }
        emptyAction={
          planFilters.length > 0 ? (
            <Button size="sm" variant="secondary" onClick={() => setPlanQuery('')}>
              Limpiar filtros
            </Button>
          ) : undefined
        }
        columns={[
          {
            key: 'code',
            label: 'Código',
            sortable: true,
            sortBy: 'code',
            className: 'cell-strong cell-mono',
            render: (plan) => plan.code,
          },
          {
            key: 'name',
            label: 'Plan',
            sortable: true,
            sortBy: 'name',
            render: (plan) => plan.name,
          },
          {
            key: 'careerName',
            label: 'Carrera',
            sortable: true,
            sortBy: 'careerName',
            render: (plan) => plan.careerName ?? '—',
          },
          {
            key: 'year',
            label: 'Año',
            sortable: true,
            sortBy: 'year',
            render: (plan) => plan.year,
          },
          {
            key: 'courseCount',
            label: 'Cursos',
            sortable: true,
            sortBy: 'courseCount',
            render: (plan) => plan.courseCount ?? 0,
          },
          {
            key: 'totalCredits',
            label: 'Créditos',
            sortable: true,
            sortBy: 'totalCredits',
            render: (plan) => plan.totalCredits ?? 0,
          },
          {
            key: 'active',
            label: 'Estado',
            sortable: true,
            sortBy: 'active',
            render: (plan) => (
              <Badge variant={plan.active === false ? 'danger' : 'success'} size="sm" dot>
                {plan.active === false ? 'Inactivo' : 'Activo'}
              </Badge>
            ),
          },
          {
            key: 'actions',
            label: 'Acciones',
            align: 'center',
            render: (plan) => (
              <div className="action-group" style={{ justifyContent: 'center' }}>
                <button type="button" className="action-btn primary" title="Malla curricular" aria-label={`Malla de ${plan.code}`} onClick={() => openMalla(plan)}>
                  <BookOpen size={15} />
                </button>
                {canEdit && (
                  <button type="button" className="action-btn primary" title="Editar" aria-label={`Editar ${plan.code}`} onClick={() => openPlanModal(plan)}>
                    <Pencil size={15} />
                  </button>
                )}
                {canDelete && plan.active !== false && (
                  <button type="button" className="action-btn danger" title="Desactivar" aria-label={`Desactivar ${plan.code}`} onClick={() => handleDelete(plan)}>
                    <Trash2 size={15} />
                  </button>
                )}
              </div>
            ),
          },
        ] satisfies DataTableColumn<StudyPlanDto>[]}
      />

      <Pagination
        page={safePlanPage}
        pageSize={planPageSize}
        total={visiblePlans.length}
        itemLabel="planes"
        onChange={setPlanPage}
        onPageSizeChange={(nextSize) => {
          setPlanPageSize(nextSize);
          setPlanPage(1);
        }}
      />

      {planModal && (
        <AcademicModal
          title={planForm.id ? 'Editar Plan' : 'Registrar Plan'}
          subtitle="Define la carrera, el año y el código del plan."
          icon={<ClipboardList size={20} color="var(--primary)" />}
          isDirty={planModalDirty}
          onClose={() => setPlanModal(false)}
        >
          <AcademicFormError message={formError} />
          <form onSubmit={handleSavePlan} className="modal-form">
            <FormSummary
              icon={<ClipboardList size={18} />}
              title={planForm.name.trim() || 'Nuevo plan'}
              subtitle={planForm.code.trim() || 'Código por definir'}
              meta={[
                careers.find((career) => career.id === planForm.careerId)?.name || 'Carrera por definir',
                planForm.year ? `Año ${planForm.year}` : 'Año por definir',
              ]}
              progress={Math.round(([planForm.code, planForm.name, planForm.careerId, planForm.year].filter((value) => String(value ?? '').trim() && value !== 0).length / 4) * 100)}
              progressLabel="4 campos clave"
            />
            <div className="form-section">Identificación del plan</div>
            <div className="modal-field-grid">
              <AcademicField label="Código" icon={<Hash size={13} />} required valid={planForm.code.trim().length > 1} hint="Formato recomendado: PLAN-IS-2026.">
                <input style={academicInputStyle} required value={planForm.code} onChange={(e) => setPlanForm({ ...planForm, code: e.target.value })} placeholder="Ej. PLAN-IS-2026" />
              </AcademicField>
              <AcademicField label="Nombre" icon={<FileText size={13} />} required valid={planForm.name.trim().length > 2}>
                <input style={academicInputStyle} required value={planForm.name} onChange={(e) => setPlanForm({ ...planForm, name: e.target.value })} placeholder="Ej. Plan de Estudios 2026" />
              </AcademicField>
            </div>

            <div className="form-section">Adscripción académica</div>
            <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(min(220px, 100%), 1fr))', gap: '12px' }}>
              <AcademicField label="Carrera" icon={<GraduationCap size={13} />} required valid={Boolean(planForm.careerId)}>
                <Select style={academicInputStyle} required value={planForm.careerId || ''} onChange={(e) => setPlanForm({ ...planForm, careerId: Number(e.target.value) })}>
                  <option value="">— Seleccione una carrera —</option>
                  {careers.filter((c) => c.active !== false || c.id === planForm.careerId).map((c) => (
                    <option key={c.id} value={c.id}>{c.name}</option>
                  ))}
                </Select>
              </AcademicField>
              <AcademicField label="Año" icon={<CalendarDays size={13} />} required valid={planForm.year >= 2000 && planForm.year <= 2100}>
                <input style={academicInputStyle} type="number" min={2000} max={2100} required value={planForm.year} onChange={(e) => setPlanForm({ ...planForm, year: Number(e.target.value) })} placeholder="Ej. 2026" />
              </AcademicField>
            </div>
            <AcademicField label="Descripción" icon={<AlignLeft size={13} />} optional valid={Boolean(planForm.description?.trim())} hint="Resume el enfoque o alcance de este plan de estudios.">
              <input style={academicInputStyle} value={planForm.description ?? ''} onChange={(e) => setPlanForm({ ...planForm, description: e.target.value })} placeholder="Ej. Malla curricular orientada a desarrollo de software y ciencia de datos" />
            </AcademicField>
            <div className="modal-form-footer">
              <Button type="button" variant="secondary" onClick={() => setPlanModal(false)}>Cancelar</Button>
              <Button type="submit" variant="primary" isLoading={isSubmitting}>{planForm.id ? 'Guardar cambios' : 'Registrar plan'}</Button>
            </div>
          </form>
        </AcademicModal>
      )}

      {selectedPlan && (
        <AcademicModal
          title={`Malla curricular · ${selectedPlan.code}`}
          subtitle={selectedPlan.name}
          icon={<BookOpen size={20} color="var(--accent-cyan)" />}
          maxWidth="820px"
          isDirty={courseToAdd > 0}
          onClose={() => setSelectedPlan(null)}
        >
          {mallaLoading ? (
            <LoadingSpinner message="Cargando malla curricular..." />
          ) : (
            <>
              <div className="data-table-wrap" role="region" aria-label="Cursos del plan de estudios" tabIndex={0} style={{ marginBottom: '16px' }}>
                <table className="data-table data-table--stack">
                  <colgroup>
                  <col style={{ width: '10%' }} />
                  <col style={{ width: '42%' }} />
                  <col style={{ width: '12%' }} />
                  <col style={{ width: '16%' }} />
                  <col style={{ width: '20%' }} />
                  </colgroup>
                  <thead>
                    <tr><th>Ciclo</th><th>Curso</th><th>Créditos</th><th>Obligatorio</th><th>Acciones</th></tr>
                  </thead>
                  <tbody>
                    {planCourses.map((pc) => (
                      <tr key={pc.id}>
                        <td>{pc.cycle}</td>
                        <td><span className="cell-mono">{pc.courseCode}</span> · {pc.courseName}</td>
                        <td>{pc.credits}</td>
                        <td>{pc.mandatory ? 'Sí' : 'No'}</td>
                        <td>
                          {canEdit && (
                            <button type="button" className="action-btn danger" title="Retirar" aria-label={`Retirar ${pc.courseCode}`} onClick={() => handleRemoveCourse(pc)}>
                              <Trash2 size={15} />
                            </button>
                          )}
                        </td>
                      </tr>
                    ))}
                    {planCourses.length === 0 && (
                      <tr>
                <td colSpan={5}>
                  <EmptyState
                          compact
                    icon={<BookOpen size={22} />}
                    title="La malla aún no tiene cursos"
                    description="Agrega cursos al plan para construir la ruta curricular."
                  />
                </td>
              </tr>
                    )}
                  </tbody>
                </table>
              </div>

              {canEdit && (
                <form onSubmit={handleAddCourse} style={{ display: 'grid', gridTemplateColumns: '2fr 1fr auto auto', gap: '10px', alignItems: 'end' }}>
                  <AcademicField label="Agregar curso" required valid={courseToAdd > 0}>
                    <Select style={academicInputStyle} value={courseToAdd || ''} onChange={(e) => setCourseToAdd(Number(e.target.value))}>
                      <option value="">— Seleccione un curso —</option>
                      {availableCourses.map((c) => <option key={c.id} value={c.id}>{c.code} · {c.name}</option>)}
                    </Select>
                  </AcademicField>
                  <AcademicField label="Ciclo" required valid={cycleToAdd >= 1 && cycleToAdd <= 20}>
                    <input style={academicInputStyle} type="number" min={1} max={20} value={cycleToAdd} onChange={(e) => setCycleToAdd(Number(e.target.value))} />
                  </AcademicField>
                  <label style={{ display: 'flex', alignItems: 'center', gap: '6px', fontSize: 'var(--text-sm)', paddingBottom: '8px' }}>
                    <input type="checkbox" checked={mandatoryToAdd} onChange={(e) => setMandatoryToAdd(e.target.checked)} />
                    Obligatorio
                  </label>
                  <Button type="submit" size="sm" disabled={!courseToAdd}>Agregar</Button>
                </form>
              )}
            </>
          )}
        </AcademicModal>
      )}
    </div>
  );
};
