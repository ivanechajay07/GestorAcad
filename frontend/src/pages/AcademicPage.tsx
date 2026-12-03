import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';

import { Select } from '../components/ui/Select';
import { Badge } from '../components/ui/Badge';

import { Button } from '../components/ui/Button';

import { LoadingSpinner } from '../components/ui/LoadingSpinner';

import { PageHeader } from '../components/ui/PageHeader';
import { DatePicker } from '../components/ui/DatePicker';
import { SectionHeader } from '../components/ui/SectionHeader';
import { FormSummary } from '../components/ui/FormSummary';
import { Pagination } from '../components/ui/Pagination';
import { DataTable } from '../components/ui/DataTable';
import type { ActiveFilterChip, DataTableColumn, DataTableSort } from '../components/ui/DataTable';
import { Toolbar } from '../components/ui/Toolbar';

import { useAuth } from '../contexts/AuthContext';

import { useConfirm } from '../contexts/ConfirmContext';

import { useToast } from '../contexts/ToastContext';

import { academicService } from '../services/academicService';

import type { AcademicPeriodDto, CourseDto } from '../services/academicService';

import { AcademicField, AcademicFormError, AcademicModal, academicErrMsg, academicFormatDate, academicInputStyle } from '../components/academic/AcademicUi';

import { StudyPlansTab } from '../components/academic/StudyPlansTab';

import { SectionsTab } from '../components/academic/SectionsTab';

import { EnrollmentsTab } from '../components/academic/EnrollmentsTab';

import { CoursePrerequisitesModal } from '../components/academic/CoursePrerequisitesModal';

import {

  AlignLeft,

  ArrowRight,

  Award,

  BookOpen,

  CalendarDays,

  CheckCircle2,

  ClipboardList,

  Clock,

  FileText,

  GitBranch,

  Grid3X3,

  Hash,

  Layers,

  Pencil,

  Plus,

  RefreshCw,

  Search,

  Trash2,

  UserCheck,

} from 'lucide-react';



type TabKey = 'periods' | 'courses' | 'plans' | 'sections' | 'enrollments';



const COURSE_TYPES: { value: string; label: string }[] = [

  { value: 'GENERAL', label: 'Formación general' },

  { value: 'ESPECIFICO', label: 'Formación específica' },

  { value: 'ELECTIVO', label: 'Electivo' },

];



const inputStyle = academicInputStyle;

const errMsg = academicErrMsg;

const formatDate = academicFormatDate;

const formatDateRange = (value?: string): string => formatDate(value).replace(/ /g, '\u00A0');

const Field = AcademicField;

const Modal = AcademicModal;



const emptyPeriod = (): AcademicPeriodDto => ({

  code: '',

  name: '',

  startDate: '',

  endDate: '',

  enrollmentStart: '',

  enrollmentEnd: '',

});



const emptyCourse = (): CourseDto => ({

  code: '',

  name: '',

  credits: 3,

  theoryHours: 2,

  practiceHours: 2,

  type: 'GENERAL',

  description: '',

});



export const AcademicPage: React.FC = () => {

  const { hasPermission } = useAuth();

  const { confirm } = useConfirm();

  const toast = useToast();



  const canViewPeriods = hasPermission('PERIODO_VIEW');

  const canViewCourses = hasPermission('CURSO_VIEW');

  const canViewPlans = hasPermission('PLAN_VIEW');

  const canViewSections = hasPermission('SECCION_VIEW');

  const canViewEnrollments = hasPermission('MATRICULA_VIEW');

  const canCreatePeriod = hasPermission('PERIODO_CREATE');

  const canEditPeriod = hasPermission('PERIODO_EDIT');

  const canDeletePeriod = hasPermission('PERIODO_DELETE');

  const canCreateCourse = hasPermission('CURSO_CREATE');

  const canEditCourse = hasPermission('CURSO_EDIT');

  const canDeleteCourse = hasPermission('CURSO_DELETE');



  const [searchParams] = useSearchParams();

  const canOpenTab = (tab: string | null): tab is TabKey => (
    (tab === 'periods' && canViewPeriods)
    || (tab === 'courses' && canViewCourses)
    || (tab === 'plans' && canViewPlans)
    || (tab === 'sections' && canViewSections)
    || (tab === 'enrollments' && canViewEnrollments)
  );

  const requestedTab = searchParams.get('tab');

  const initialTab: TabKey = canOpenTab(requestedTab)

    ? requestedTab

    : canViewPeriods

      ? 'periods'

      : canViewCourses

        ? 'courses'

        : canViewPlans

          ? 'plans'

          : canViewSections

            ? 'sections'

            : 'enrollments';



  const [activeTab, setActiveTab] = useState<TabKey>(initialTab);

  const [periods, setPeriods] = useState<AcademicPeriodDto[]>([]);

  const [courses, setCourses] = useState<CourseDto[]>([]);

  const [loading, setLoading] = useState(true);



  const [periodModal, setPeriodModal] = useState(false);

  const [periodForm, setPeriodForm] = useState<AcademicPeriodDto>(emptyPeriod());

  const [periodInitialSnapshot, setPeriodInitialSnapshot] = useState('');

  const [courseModal, setCourseModal] = useState(false);

  const [courseForm, setCourseForm] = useState<CourseDto>(emptyCourse());

  const [courseInitialSnapshot, setCourseInitialSnapshot] = useState('');

  const [periodSearch, setPeriodSearch] = useState('');

  const [periodSort, setPeriodSort] = useState<DataTableSort | null>(null);

  const [periodPage, setPeriodPage] = useState(1);

  const [periodPageSize, setPeriodPageSize] = useState(10);

  const [courseSearch, setCourseSearch] = useState('');

  const [courseTypeFilter, setCourseTypeFilter] = useState('ALL');

  const [courseSort, setCourseSort] = useState<DataTableSort | null>(null);

  const [coursePage, setCoursePage] = useState(1);

  const [coursePageSize, setCoursePageSize] = useState(10);

  const [prereqCourse, setPrereqCourse] = useState<CourseDto | null>(null);

  const [formError, setFormError] = useState<string | null>(null);

  const [isSubmitting, setIsSubmitting] = useState(false);



  const reload = useCallback(async () => {

    setLoading(true);

    const tasks: Promise<unknown>[] = [];

    if (canViewPeriods) {

      tasks.push(academicService.getPeriods().then((res) => setPeriods(res.data)));

    }

    if (canViewCourses) {

      tasks.push(academicService.getCourses().then((res) => setCourses(res.data)));

    }

    try {

      const results = await Promise.allSettled(tasks);

      const failed = results.find((r) => r.status === 'rejected');

      if (failed && failed.status === 'rejected') {

        toast.error(errMsg(failed.reason, 'No se pudo cargar la estructura académica'));

      }

    } finally {

      setLoading(false);

    }

  }, [canViewPeriods, canViewCourses, toast]);



  useEffect(() => {

    reload();

  }, [reload]);



  const currentPeriod = useMemo(() => periods.find((p) => p.current && p.active !== false), [periods]);

  const totalCredits = useMemo(

    () => courses.filter((c) => c.active !== false).reduce((sum, c) => sum + c.credits, 0),

    [courses]

  );



  const flashSuccess = (message: string) => toast.success(message);



  const headerStats = [

    ...(canViewPeriods

      ? [

          { label: 'Periodos', value: periods.length },

          { label: 'Periodo vigente', value: currentPeriod?.code ?? '—' },

        ]

      : []),

    ...(canViewCourses

      ? [

          { label: 'Cursos', value: courses.length },

          { label: 'Créditos del catálogo', value: totalCredits },

        ]

      : []),

  ];



  const filteredPeriods = useMemo(() => {
    const query = periodSearch.trim().toLocaleLowerCase();
    const list = periods.filter((period) => (
      !query
      || period.code.toLocaleLowerCase().includes(query)
      || period.name.toLocaleLowerCase().includes(query)
    ));
    if (!periodSort) return list;
    const factor = periodSort.direction === 'asc' ? 1 : -1;
    return [...list].sort((a, b) => {
      if (periodSort.key === 'active') {
        const rank = (p: AcademicPeriodDto) => (p.current && p.active !== false ? 2 : p.active === false ? 0 : 1);
        return (rank(a) - rank(b)) * factor;
      }
      const getText = (p: AcademicPeriodDto) => {
        if (periodSort.key === 'code') return p.code;
        if (periodSort.key === 'name') return p.name;
        if (periodSort.key === 'startDate') return p.startDate;
        if (periodSort.key === 'enrollmentStart') return p.enrollmentStart ?? '';
        return '';
      };
      return getText(a).localeCompare(getText(b), 'es', { sensitivity: 'base' }) * factor;
    });
  }, [periods, periodSearch, periodSort]);

  const filteredCourses = useMemo(() => {
    const query = courseSearch.trim().toLocaleLowerCase();
    const list = courses.filter((course) => {
      const matchesQuery =
        !query
        || course.code.toLocaleLowerCase().includes(query)
        || course.name.toLocaleLowerCase().includes(query);
      const matchesType = courseTypeFilter === 'ALL' || course.type === courseTypeFilter;
      return matchesQuery && matchesType;
    });
    if (!courseSort) return list;
    const factor = courseSort.direction === 'asc' ? 1 : -1;
    return [...list].sort((a, b) => {
      if (courseSort.key === 'credits') return (a.credits - b.credits) * factor;
      if (courseSort.key === 'totalHours') {
        const totalA = a.totalHours ?? a.theoryHours + a.practiceHours;
        const totalB = b.totalHours ?? b.theoryHours + b.practiceHours;
        return (totalA - totalB) * factor;
      }
      if (courseSort.key === 'active') {
        return (((a.active !== false) ? 1 : 0) - ((b.active !== false) ? 1 : 0)) * factor;
      }
      const getText = (c: CourseDto) => {
        if (courseSort.key === 'code') return c.code;
        if (courseSort.key === 'name') return c.name;
        if (courseSort.key === 'type') return COURSE_TYPES.find((t) => t.value === c.type)?.label ?? c.type;
        return '';
      };
      return getText(a).localeCompare(getText(b), 'es', { sensitivity: 'base' }) * factor;
    });
  }, [courses, courseSearch, courseTypeFilter, courseSort]);

  const periodTotalPages = Math.max(1, Math.ceil(filteredPeriods.length / periodPageSize));

  const safePeriodPage = Math.min(periodPage, periodTotalPages);

  const pagedPeriods = useMemo(
    () => filteredPeriods.slice((safePeriodPage - 1) * periodPageSize, safePeriodPage * periodPageSize),
    [filteredPeriods, safePeriodPage, periodPageSize]
  );

  const courseTotalPages = Math.max(1, Math.ceil(filteredCourses.length / coursePageSize));

  const safeCoursePage = Math.min(coursePage, courseTotalPages);

  const pagedCourses = useMemo(
    () => filteredCourses.slice((safeCoursePage - 1) * coursePageSize, safeCoursePage * coursePageSize),
    [filteredCourses, safeCoursePage, coursePageSize]
  );

  useEffect(() => {
    setPeriodPage(1);
  }, [periodSearch, periodSort]);

  useEffect(() => {
    setCoursePage(1);
  }, [courseSearch, courseTypeFilter, courseSort]);

  const periodFilterChips = useMemo<ActiveFilterChip[]>(() => (
    periodSearch.trim()
      ? [{ key: 'search', label: 'Búsqueda', value: periodSearch.trim(), onRemove: () => setPeriodSearch('') }]
      : []
  ), [periodSearch]);

  const courseFilterChips = useMemo<ActiveFilterChip[]>(() => {
    const chips: ActiveFilterChip[] = [];
    if (courseSearch.trim()) {
      chips.push({ key: 'search', label: 'Búsqueda', value: courseSearch.trim(), onRemove: () => setCourseSearch('') });
    }
    if (courseTypeFilter !== 'ALL') {
      chips.push({
        key: 'type',
        label: 'Tipo',
        value: COURSE_TYPES.find((t) => t.value === courseTypeFilter)?.label ?? courseTypeFilter,
        onRemove: () => setCourseTypeFilter('ALL'),
      });
    }
    return chips;
  }, [courseSearch, courseTypeFilter]);

  const openPeriodModal = (period?: AcademicPeriodDto) => {

    setFormError(null);

    const initial = period ? { ...period } : emptyPeriod();

    setPeriodForm(initial);
    setPeriodInitialSnapshot(JSON.stringify(initial));

    setPeriodModal(true);

  };



  const openCourseModal = (course?: CourseDto) => {

    setFormError(null);

    const initial = course ? { ...course } : emptyCourse();

    setCourseForm(initial);
    setCourseInitialSnapshot(JSON.stringify(initial));

    setCourseModal(true);

  };



  const handleSavePeriod = async (event: React.FormEvent) => {

    event.preventDefault();

    setIsSubmitting(true);

    setFormError(null);

    try {

      const payload: AcademicPeriodDto = {

        ...periodForm,

        enrollmentStart: periodForm.enrollmentStart || undefined,

        enrollmentEnd: periodForm.enrollmentEnd || undefined,

      };

      if (periodForm.id) {

        await academicService.updatePeriod(periodForm.id, payload);

      } else {

        await academicService.createPeriod(payload);

      }

      setPeriodModal(false);

      flashSuccess(periodForm.id ? 'Periodo actualizado correctamente.' : 'Periodo registrado correctamente.');

      await reload();

    } catch (err) {

      setFormError(errMsg(err, 'No se pudo guardar el periodo'));

    } finally {

      setIsSubmitting(false);

    }

  };



  const handleSaveCourse = async (event: React.FormEvent) => {

    event.preventDefault();

    setIsSubmitting(true);

    setFormError(null);

    try {

      if (courseForm.id) {

        await academicService.updateCourse(courseForm.id, courseForm);

      } else {

        await academicService.createCourse(courseForm);

      }

      setCourseModal(false);

      flashSuccess(courseForm.id ? 'Curso actualizado correctamente.' : 'Curso registrado correctamente.');

      await reload();

    } catch (err) {

      setFormError(errMsg(err, 'No se pudo guardar el curso'));

    } finally {

      setIsSubmitting(false);

    }

  };



  const handleActivatePeriod = async (period: AcademicPeriodDto) => {

    if (!period.id) return;

    const ok = await confirm({

      title: 'Activar periodo académico',

      message: `¿Marcar ${period.code} como periodo vigente? El Dashboard y las notificaciones usarán este periodo.`,

      confirmLabel: 'Activar',

    });

    if (!ok) return;

    try {

      await academicService.activatePeriod(period.id);

      flashSuccess(`Periodo ${period.code} activado.`);

      await reload();

    } catch (err) {

      toast.error(errMsg(err, 'No se pudo activar el periodo'));

    }

  };



  const handleDeletePeriod = async (period: AcademicPeriodDto) => {

    if (!period.id) return;

    const ok = await confirm({

      title: 'Desactivar periodo',

      message: `¿Desactivar el periodo ${period.code}? No podrá usarse en nuevas secciones o matrículas.`,

      confirmLabel: 'Desactivar',

      variant: 'danger',

    });

    if (!ok) return;

    try {

      await academicService.deletePeriod(period.id);

      setPeriods((prev) => prev.map((p) => (p.id === period.id ? { ...p, active: false } : p)));

      flashSuccess('Periodo desactivado.');

    } catch (err) {

      toast.error(errMsg(err, 'No se pudo desactivar el periodo'));

    }

  };



  const handleDeleteCourse = async (course: CourseDto) => {

    if (!course.id) return;

    const ok = await confirm({

      title: 'Desactivar curso',

      message: `¿Desactivar el curso ${course.code}?`,

      confirmLabel: 'Desactivar',

      variant: 'danger',

    });

    if (!ok) return;

    try {

      await academicService.deleteCourse(course.id);

      setCourses((prev) => prev.map((c) => (c.id === course.id ? { ...c, active: false } : c)));

      flashSuccess('Curso desactivado.');

    } catch (err) {

      toast.error(errMsg(err, 'No se pudo desactivar el curso'));

    }

  };



  const tabButton = (key: TabKey, label: string, icon: React.ReactNode) => (

    <button

      key={key}

      type="button"

      role="tab"

      aria-selected={activeTab === key}

      className={`academic-tab${activeTab === key ? ' active' : ''}`}

      onClick={() => setActiveTab(key)}

    >

      {icon}

      {label}

    </button>

  );



  return (

    <div className="page-stack">

      <PageHeader

        title="Estructura Académica"

        subtitle={

          canViewPeriods

            ? 'Periodos, planes de estudio, secciones y matrícula en un solo lugar.'

            : 'Catálogo de cursos de la institución.'

        }

        icon={<Layers size={26} color="#ffffff" />}

        breadcrumbs={[{ label: 'Gestión Académica' }, { label: 'Estructura Académica' }]}

        stats={headerStats}

      />



      <div className="academic-tabs" role="tablist" aria-label="Secciones del módulo académico">

        {canViewPeriods && tabButton('periods', 'Periodos', <CalendarDays size={15} />)}

        {canViewCourses && tabButton('courses', 'Cursos', <BookOpen size={15} />)}

        {canViewPlans && tabButton('plans', 'Planes de estudio', <ClipboardList size={15} />)}

        {canViewSections && tabButton('sections', 'Secciones', <Grid3X3 size={15} />)}

        {canViewEnrollments && tabButton('enrollments', 'Matrículas', <UserCheck size={15} />)}

      </div>



      {loading ? (

        <LoadingSpinner message="Consultando la estructura académica..." />

      ) : (

        <>

          {activeTab === 'periods' && canViewPeriods && (

            <div className="glass-panel" style={{ padding: '18px' }}>

              <SectionHeader
                compact
                icon={<CalendarDays size={18} />}
                eyebrow="Calendario"
                title={`Periodos académicos (${periods.length})`}
                description="Vigencia de clases y ventana de matrícula."
                aside={
                  <>
                    <Button variant="secondary" size="sm" onClick={reload} leftIcon={<RefreshCw size={15} />}>
                      Actualizar
                    </Button>
                    {canCreatePeriod && (
                      <Button size="sm" onClick={() => openPeriodModal()} leftIcon={<Plus size={15} />}>
                        Nuevo Periodo
                      </Button>
                    )}
                  </>
                }
              />

              <Toolbar>
                <div className="search-box">
                  <Search size={16} color="var(--text-muted)" />
                  <input
                    type="search"
                    placeholder="Buscar periodo por código o nombre..."
                    value={periodSearch}
                    onChange={(event) => setPeriodSearch(event.target.value)}
                  />
                </div>
              </Toolbar>

              <DataTable<AcademicPeriodDto>
                rows={pagedPeriods}
                rowKey={(period) => period.id ?? period.code}
                tableClassName="table--periods"
                sort={periodSort}
                onSortChange={setPeriodSort}
                activeFilters={periodFilterChips}
                onClearAllFilters={() => setPeriodSearch('')}
                onRowClick={canEditPeriod ? (period) => openPeriodModal(period) : undefined}
                emptyIcon={<CalendarDays size={22} />}
                emptyTitle={periods.length === 0 ? 'Sin periodos registrados' : 'Sin coincidencias'}
                emptyDescription={
                  periods.length === 0
                    ? 'Crea el primer periodo para habilitar la programación académica y la matrícula.'
                    : 'Ajusta o limpia la búsqueda para ver otros periodos.'
                }
                emptyAction={
                  periodFilterChips.length > 0 ? (
                    <Button size="sm" variant="ghost" onClick={() => setPeriodSearch('')}>
                      Limpiar filtros
                    </Button>
                  ) : undefined
                }
                columns={[
                  {
                    key: 'code',
                    label: 'Código',
                    width: '12%',
                    sortable: true,
                    cellClassName: 'cell-strong cell-mono table-code',
                    render: (period) => period.code,
                  },
                  {
                    key: 'name',
                    label: 'Nombre',
                    width: '25%',
                    sortable: true,
                    render: (period) => period.name,
                  },
                  {
                    key: 'startDate',
                    label: 'Clases',
                    width: '20%',
                    sortable: true,
                    render: (period) => (
                      <span
                        className="date-range"
                        title={`${formatDate(period.startDate)} → ${formatDate(period.endDate)}`}
                      >
                        <span>{formatDateRange(period.startDate)}</span>
                        <ArrowRight size={12} aria-hidden="true" />
                        <span>{formatDateRange(period.endDate)}</span>
                      </span>
                    ),
                  },
                  {
                    key: 'enrollmentStart',
                    label: 'Matrícula',
                    width: '20%',
                    sortable: true,
                    render: (period) => (
                      period.enrollmentStart || period.enrollmentEnd ? (
                        <span
                          className="date-range"
                          title={`${formatDate(period.enrollmentStart)} → ${formatDate(period.enrollmentEnd)}`}
                        >
                          <span>{formatDateRange(period.enrollmentStart)}</span>
                          <ArrowRight size={12} aria-hidden="true" />
                          <span>{formatDateRange(period.enrollmentEnd)}</span>
                        </span>
                      ) : (
                        <span className="cell-muted">—</span>
                      )
                    ),
                  },
                  {
                    key: 'active',
                    label: 'Estado',
                    width: '11%',
                    sortable: true,
                    render: (period) => (
                      period.current && period.active !== false ? (
                        <Badge variant="success" size="sm" dot>Vigente</Badge>
                      ) : period.active === false ? (
                        <Badge variant="danger" size="sm" dot>Inactivo</Badge>
                      ) : (
                        <Badge variant="outline" size="sm">Disponible</Badge>
                      )
                    ),
                  },
                  {
                    key: 'actions',
                    label: 'Acciones',
                    width: '12%',
                    align: 'center',
                    render: (period) => (
                      <div className="action-group" style={{ justifyContent: 'center' }}>
                        {canEditPeriod && period.active !== false && !period.current && (
                          <button
                            type="button"
                            className="action-btn primary"
                            title="Activar periodo"
                            aria-label={`Activar ${period.code}`}
                            onClick={() => handleActivatePeriod(period)}
                          >
                            <CheckCircle2 size={15} />
                          </button>
                        )}
                        {canEditPeriod && (
                          <button
                            type="button"
                            className="action-btn primary"
                            title="Editar"
                            aria-label={`Editar ${period.code}`}
                            onClick={() => openPeriodModal(period)}
                          >
                            <Pencil size={15} />
                          </button>
                        )}
                        {canDeletePeriod && period.active !== false && !period.current && (
                          <button
                            type="button"
                            className="action-btn danger"
                            title="Desactivar"
                            aria-label={`Desactivar ${period.code}`}
                            onClick={() => handleDeletePeriod(period)}
                          >
                            <Trash2 size={15} />
                          </button>
                        )}
                      </div>
                    ),
                  },
                ] as DataTableColumn<AcademicPeriodDto>[]}
              />

              <Pagination
                page={safePeriodPage}
                pageSize={periodPageSize}
                total={filteredPeriods.length}
                itemLabel="periodos"
                onChange={setPeriodPage}
                onPageSizeChange={(nextSize) => {
                  setPeriodPageSize(nextSize);
                  setPeriodPage(1);
                }}
              />

            </div>

          )}



          {activeTab === 'courses' && canViewCourses && (

            <div className="glass-panel" style={{ padding: '18px' }}>

              <SectionHeader
                compact
                icon={<BookOpen size={18} />}
                eyebrow="Catálogo"
                title={`Catálogo de cursos (${courses.length})`}
                description="Créditos, carga horaria y vigencia de cada curso."
                aside={
                  <>
                    <Button variant="secondary" size="sm" onClick={reload} leftIcon={<RefreshCw size={15} />}>
                      Actualizar
                    </Button>
                    {canCreateCourse && (
                      <Button size="sm" onClick={() => openCourseModal()} leftIcon={<Plus size={15} />}>
                        Nuevo Curso
                      </Button>
                    )}
                  </>
                }
              />

              <Toolbar>
                <div className="search-box">
                  <Search size={16} color="var(--text-muted)" />
                  <input
                    type="search"
                    placeholder="Buscar curso por código o nombre..."
                    value={courseSearch}
                    onChange={(event) => setCourseSearch(event.target.value)}
                  />
                </div>
                <Select
                  className="field-select"
                  aria-label="Filtrar por tipo de curso"
                  value={courseTypeFilter}
                  onChange={(event) => setCourseTypeFilter(event.target.value)}
                >
                  <option value="ALL">Todos los tipos</option>
                  {COURSE_TYPES.map((type) => (
                    <option key={type.value} value={type.value}>{type.label}</option>
                  ))}
                </Select>
              </Toolbar>

              <DataTable<CourseDto>
                rows={pagedCourses}
                rowKey={(course) => course.id ?? course.code}
                tableClassName="table--courses"
                sort={courseSort}
                onSortChange={setCourseSort}
                activeFilters={courseFilterChips}
                onClearAllFilters={() => { setCourseSearch(''); setCourseTypeFilter('ALL'); }}
                onRowClick={canEditCourse ? (course) => openCourseModal(course) : undefined}
                emptyIcon={<BookOpen size={22} />}
                emptyTitle={courses.length === 0 ? 'Sin cursos registrados' : 'Sin coincidencias'}
                emptyDescription={
                  courses.length === 0
                    ? 'Crea el primer curso del catálogo para empezar a construir planes de estudio.'
                    : 'Ajusta o limpia los filtros para ver otros cursos.'
                }
                emptyAction={
                  courseFilterChips.length > 0 ? (
                    <Button size="sm" variant="ghost" onClick={() => { setCourseSearch(''); setCourseTypeFilter('ALL'); }}>
                      Limpiar filtros
                    </Button>
                  ) : undefined
                }
                columns={[
                  {
                    key: 'code',
                    label: 'Código',
                    width: '11%',
                    sortable: true,
                    cellClassName: 'cell-strong cell-mono',
                    render: (course) => course.code,
                  },
                  {
                    key: 'name',
                    label: 'Curso',
                    width: '27%',
                    sortable: true,
                    render: (course) => course.name,
                  },
                  {
                    key: 'credits',
                    label: 'Créditos',
                    width: '9%',
                    sortable: true,
                    render: (course) => course.credits,
                  },
                  {
                    key: 'totalHours',
                    label: 'Horas (T / P / Total)',
                    width: '16%',
                    sortable: true,
                    render: (course) => `${course.theoryHours} / ${course.practiceHours} / ${course.totalHours ?? course.theoryHours + course.practiceHours}`,
                  },
                  {
                    key: 'type',
                    label: 'Tipo',
                    width: '14%',
                    sortable: true,
                    render: (course) => (
                      <Badge variant="role" size="sm">{COURSE_TYPES.find((t) => t.value === course.type)?.label ?? course.type}</Badge>
                    ),
                  },
                  {
                    key: 'active',
                    label: 'Estado',
                    width: '9%',
                    sortable: true,
                    render: (course) => (
                      <Badge variant={course.active === false ? 'danger' : 'success'} size="sm" dot>
                        {course.active === false ? 'Inactivo' : 'Activo'}
                      </Badge>
                    ),
                  },
                  {
                    key: 'actions',
                    label: 'Acciones',
                    width: '14%',
                    align: 'center',
                    render: (course) => (
                      <div className="action-group" style={{ justifyContent: 'center' }}>
                        {canEditCourse && (
                          <button
                            type="button"
                            className="action-btn primary"
                            title="Prerrequisitos"
                            aria-label={`Prerrequisitos de ${course.code}`}
                            onClick={() => setPrereqCourse(course)}
                          >
                            <GitBranch size={15} />
                          </button>
                        )}
                        {canEditCourse && (
                          <button
                            type="button"
                            className="action-btn primary"
                            title="Editar"
                            aria-label={`Editar ${course.code}`}
                            onClick={() => openCourseModal(course)}
                          >
                            <Pencil size={15} />
                          </button>
                        )}
                        {canDeleteCourse && course.active !== false && (
                          <button
                            type="button"
                            className="action-btn danger"
                            title="Desactivar"
                            aria-label={`Desactivar ${course.code}`}
                            onClick={() => handleDeleteCourse(course)}
                          >
                            <Trash2 size={15} />
                          </button>
                        )}
                      </div>
                    ),
                  },
                ] as DataTableColumn<CourseDto>[]}
              />

              <Pagination
                page={safeCoursePage}
                pageSize={coursePageSize}
                total={filteredCourses.length}
                itemLabel="cursos"
                onChange={setCoursePage}
                onPageSizeChange={(nextSize) => {
                  setCoursePageSize(nextSize);
                  setCoursePage(1);
                }}
              />

            </div>

          )}



          {activeTab === 'plans' && canViewPlans && <StudyPlansTab />}

          {activeTab === 'sections' && canViewSections && <SectionsTab />}

          {activeTab === 'enrollments' && canViewEnrollments && <EnrollmentsTab />}

        </>

      )}



      {periodModal && (

        <Modal

          title={periodForm.id ? 'Editar Periodo' : 'Registrar Periodo'}

          subtitle="Define el calendario lectivo y la ventana de matrícula."

          icon={<CalendarDays size={20} color="var(--primary)" />}

          isDirty={periodInitialSnapshot !== '' && JSON.stringify(periodForm) !== periodInitialSnapshot}

          onClose={() => setPeriodModal(false)}

        >

          <AcademicFormError message={formError} />

          <form onSubmit={handleSavePeriod} className="modal-form">

            <FormSummary
              icon={<CalendarDays size={18} />}
              title={periodForm.name.trim() || 'Nuevo periodo'}
              subtitle={periodForm.code.trim() || 'Código por definir'}
              meta={[
                periodForm.startDate ? `Inicio: ${periodForm.startDate}` : 'Inicio por definir',
                periodForm.endDate ? `Fin: ${periodForm.endDate}` : 'Fin por definir',
              ]}
              progress={Math.round(([periodForm.code, periodForm.name, periodForm.startDate, periodForm.endDate].filter((value) => String(value ?? '').trim()).length / 4) * 100)}
              progressLabel="4 campos clave"
            />

            <div className="form-section">Identificación del periodo</div>

            <div className="modal-field-grid">

              <Field label="Código" icon={<Hash size={13} />} required valid={Boolean(periodForm.code.trim())} hint="Formato recomendado: AAAA-I o AAAA-II.">

                <input style={inputStyle} required value={periodForm.code} onChange={(e) => setPeriodForm({ ...periodForm, code: e.target.value })} placeholder="Ej. 2026-I" />

              </Field>

              <Field label="Nombre" icon={<FileText size={13} />} required valid={Boolean(periodForm.name.trim())}>

                <input style={inputStyle} required value={periodForm.name} onChange={(e) => setPeriodForm({ ...periodForm, name: e.target.value })} placeholder="Ej. Periodo Académico 2026-I" />

              </Field>

            </div>



            <div className="form-section">Calendario de clases</div>

            <div className="modal-field-grid">

              <Field label="Inicio de clases" icon={<CalendarDays size={13} />} required valid={Boolean(periodForm.startDate)}>

                <DatePicker style={inputStyle} required ariaLabel="Inicio de clases" value={periodForm.startDate} onChange={(next) => setPeriodForm({ ...periodForm, startDate: next })} />

              </Field>

              <Field label="Fin de clases" icon={<CalendarDays size={13} />} required valid={Boolean(periodForm.endDate)}>

                <DatePicker style={inputStyle} required ariaLabel="Fin de clases" value={periodForm.endDate} onChange={(next) => setPeriodForm({ ...periodForm, endDate: next })} />

              </Field>

            </div>



            <div className="form-section">Ventana de matrícula</div>

            <div className="modal-field-grid">

              <Field label="Inicio de matrícula" icon={<UserCheck size={13} />} optional>

                <DatePicker style={inputStyle} ariaLabel="Inicio de matrícula" value={periodForm.enrollmentStart ?? ''} onChange={(next) => setPeriodForm({ ...periodForm, enrollmentStart: next })} />

              </Field>

              <Field label="Fin de matrícula" icon={<UserCheck size={13} />} optional>

                <DatePicker style={inputStyle} ariaLabel="Fin de matrícula" value={periodForm.enrollmentEnd ?? ''} onChange={(next) => setPeriodForm({ ...periodForm, enrollmentEnd: next })} />

              </Field>

            </div>

            <div className="modal-form-footer">

              <Button type="button" variant="secondary" onClick={() => setPeriodModal(false)}>Cancelar</Button>

              <Button type="submit" variant="primary" isLoading={isSubmitting}>

                {periodForm.id ? 'Guardar cambios' : 'Registrar periodo'}

              </Button>

            </div>

          </form>

        </Modal>

      )}



      {courseModal && (

        <Modal

          title={courseForm.id ? 'Editar Curso' : 'Registrar Curso'}

          subtitle="Datos del curso, créditos y carga horaria."

          icon={<BookOpen size={20} color="var(--accent-cyan)" />}

          maxWidth="720px"

          isDirty={courseInitialSnapshot !== '' && JSON.stringify(courseForm) !== courseInitialSnapshot}

          onClose={() => setCourseModal(false)}

        >

          <AcademicFormError message={formError} />

          <form onSubmit={handleSaveCourse} className="modal-form">

            <FormSummary
              icon={<BookOpen size={18} />}
              title={courseForm.name.trim() || 'Nuevo curso'}
              subtitle={courseForm.code.trim() || 'Código por definir'}
              meta={[
                `${courseForm.credits || 0} créditos`,
                `${(courseForm.theoryHours || 0) + (courseForm.practiceHours || 0)} horas`,
                COURSE_TYPES.find((type) => type.value === courseForm.type)?.label ?? courseForm.type,
              ]}
              progress={Math.round(([courseForm.code, courseForm.name, courseForm.credits, courseForm.type].filter((value) => String(value ?? '').trim() && value !== 0).length / 4) * 100)}
              progressLabel="4 campos clave"
            />

            <div className="form-section">Identificación del curso</div>

            <div className="modal-field-grid modal-field-grid--3">

              <Field label="Código" icon={<Hash size={13} />} required valid={Boolean(courseForm.code.trim())} hint="Formato recomendado: MAT-101.">

                <input style={inputStyle} required value={courseForm.code} onChange={(e) => setCourseForm({ ...courseForm, code: e.target.value })} placeholder="Ej. MAT-101" />

              </Field>

              <Field label="Nombre" icon={<BookOpen size={13} />} required valid={Boolean(courseForm.name.trim())}>

                <input style={inputStyle} required value={courseForm.name} onChange={(e) => setCourseForm({ ...courseForm, name: e.target.value })} placeholder="Ej. Matemática I" />

              </Field>

              <Field label="Tipo" icon={<Layers size={13} />} required>

                <Select style={inputStyle} value={courseForm.type} onChange={(e) => setCourseForm({ ...courseForm, type: e.target.value })}>

                  {COURSE_TYPES.map((type) => <option key={type.value} value={type.value}>{type.label}</option>)}

                </Select>

              </Field>

            </div>



            <div className="form-section">Créditos y carga horaria</div>

            <div className="modal-field-grid modal-field-grid--3">

              <Field label="Créditos" icon={<Award size={13} />} required valid={courseForm.credits >= 1 && courseForm.credits <= 30}>

                <input style={inputStyle} type="number" min={1} max={30} required value={courseForm.credits} onChange={(e) => setCourseForm({ ...courseForm, credits: Number(e.target.value) })} placeholder="Ej. 3" />

              </Field>

              <Field label="Horas teóricas" icon={<Clock size={13} />} optional>

                <input style={inputStyle} type="number" min={0} max={40} value={courseForm.theoryHours} onChange={(e) => setCourseForm({ ...courseForm, theoryHours: Number(e.target.value) })} placeholder="Ej. 2" />

              </Field>

              <Field label="Horas prácticas" icon={<Clock size={13} />} optional>

                <input style={inputStyle} type="number" min={0} max={40} value={courseForm.practiceHours} onChange={(e) => setCourseForm({ ...courseForm, practiceHours: Number(e.target.value) })} placeholder="Ej. 2" />

              </Field>

            </div>

            <Field label="Descripción" icon={<AlignLeft size={13} />} optional>

              <input style={inputStyle} value={courseForm.description ?? ''} onChange={(e) => setCourseForm({ ...courseForm, description: e.target.value })} placeholder="Ej. Fundamentos de álgebra, funciones y cálculo diferencial" />

            </Field>

            <p className="field-hint">

              <Clock size={13} style={{ verticalAlign: '-2px', marginRight: '4px' }} />

              Horas totales: {courseForm.theoryHours + courseForm.practiceHours}

            </p>

            <div className="modal-form-footer">

              <Button type="button" variant="secondary" onClick={() => setCourseModal(false)}>Cancelar</Button>

              <Button type="submit" variant="primary" isLoading={isSubmitting}>

                {courseForm.id ? 'Guardar cambios' : 'Registrar curso'}

              </Button>

            </div>

          </form>

        </Modal>

      )}



      {prereqCourse && (

        <CoursePrerequisitesModal course={prereqCourse} onClose={() => setPrereqCourse(null)} />

      )}

    </div>

  );

};

