import { useMemo, useState } from 'react';
import { BookOpen, CheckCircle2, ClipboardList, FileText, Link2, Paperclip } from 'lucide-react';
import { Badge } from '../ui/Badge';
import { Button } from '../ui/Button';
import { EmptyState } from '../ui/EmptyState';
import type { PortalCourseworkDto, PortalMaterialDto, PortalSubmissionDto, PortalTaskDto } from '../../services/portalService';
import { todayLocalIso } from '../../utils/date';

interface StudentCourseworkPanelProps {
  coursework: PortalCourseworkDto;
  onSubmit?: (task: PortalTaskDto) => void;
  onDownloadMaterial?: (material: PortalMaterialDto) => void;
  onDownloadSubmission?: (submission: PortalSubmissionDto) => void;
  submittingId?: number | null;
}

const formatDate = (value?: string | null): string => {
  if (!value) return 'Sin fecha';
  const date = new Date(`${value}T00:00:00`);
  return Number.isNaN(date.getTime())
    ? value
    : date.toLocaleDateString('es-PE', { day: '2-digit', month: 'short', year: 'numeric' });
};

const isOverdue = (task: PortalTaskDto): boolean => {
  if (task.submission) return false;
  return task.dueDate < todayLocalIso();
};

/** Materiales y tareas de los cursos del estudiante. */
export const StudentCourseworkPanel = ({
  coursework,
  onSubmit,
  onDownloadMaterial,
  onDownloadSubmission,
  submittingId = null,
}: StudentCourseworkPanelProps) => {
  const [taskFilter, setTaskFilter] = useState<'all' | 'pending' | 'submitted' | 'graded'>('all');
  const taskCounts = useMemo(
    () => ({
      all: coursework.tasks.length,
      pending: coursework.tasks.filter((task) => !task.submission).length,
      submitted: coursework.tasks.filter((task) => task.submission && task.submission.score == null).length,
      graded: coursework.tasks.filter((task) => task.submission?.score != null).length,
    }),
    [coursework.tasks]
  );
  const visibleTasks = useMemo(
    () => coursework.tasks.filter((task) => {
      if (taskFilter === 'pending') return !task.submission;
      if (taskFilter === 'submitted') return Boolean(task.submission) && task.submission?.score == null;
      if (taskFilter === 'graded') return task.submission?.score != null;
      return true;
    }),
    [coursework.tasks, taskFilter]
  );

  if (coursework.materials.length === 0 && coursework.tasks.length === 0) {
    return (
      <EmptyState
        compact
        icon={<BookOpen size={22} />}
        title="Sin materiales ni tareas"
        description="Cuando tus docentes publiquen materiales o tareas, aparecerán en esta sección."
      />
    );
  }

  return (
    <div className="coursework">
      <section className="coursework__block" aria-label="Materiales de los cursos">
        <div className="coursework__head">
          <h4 className="coursework__title">Materiales</h4>
          <Badge variant="outline" size="sm">{coursework.materials.length}</Badge>
        </div>
        {coursework.materials.length === 0 ? (
          <p className="coursework__empty">Sin materiales publicados.</p>
        ) : (
          <ul className="material-list">
            {coursework.materials.map((material) => (
              <li className="material-card" key={material.id}>
                <span className="material-card__icon" aria-hidden="true">
                  <FileText size={16} />
                </span>
                <div className="material-card__body">
                  <div className="material-card__meta">
                    <span>{material.courseCode}-{material.sectionCode}</span>
                    <span>{formatDate(material.publishedAt?.slice(0, 10))}</span>
                  </div>
                  <strong className="material-card__title">{material.title}</strong>
                  {material.description && (
                    <p className="material-card__description">{material.description}</p>
                  )}
                </div>
                <div className="material-card__actions">
                  {material.link && (
                    <a
                      className="btn"
                      data-variant="ghost"
                      data-size="sm"
                      href={material.link}
                      target="_blank"
                      rel="noreferrer noopener"
                      aria-label={`Abrir enlace de ${material.title}`}
                    >
                      <Link2 size={14} aria-hidden="true" /> Abrir
                    </a>
                  )}
                  {material.attachmentName && onDownloadMaterial && (
                    <Button
                      size="sm"
                      variant="ghost"
                      leftIcon={<Paperclip size={14} />}
                      onClick={() => onDownloadMaterial(material)}
                      aria-label={`Descargar adjunto de ${material.title}`}
                    >
                      Adjunto
                    </Button>
                  )}
                </div>
              </li>
            ))}
          </ul>
        )}
      </section>

      <section className="coursework__block" aria-label="Tareas de los cursos">
        <div className="coursework__head">
          <h4 className="coursework__title">Tareas</h4>
          <Badge variant="outline" size="sm">{coursework.tasks.length}</Badge>
        </div>
        {coursework.tasks.length > 0 && (
          <div className="coursework__filters" role="group" aria-label="Filtrar tareas por estado">
            {([
              ['all', 'Todas'],
              ['pending', 'Pendientes'],
              ['submitted', 'Entregadas'],
              ['graded', 'Calificadas'],
            ] as const).map(([key, label]) => (
              <button
                key={key}
                type="button"
                className={`coursework__filter${taskFilter === key ? ' is-active' : ''}`}
                aria-pressed={taskFilter === key}
                onClick={() => setTaskFilter(key)}
              >
                {label}
                <span>{taskCounts[key]}</span>
              </button>
            ))}
          </div>
        )}
        {coursework.tasks.length === 0 ? (
          <p className="coursework__empty">Sin tareas publicadas.</p>
        ) : visibleTasks.length === 0 ? (
          <p className="coursework__empty">No hay tareas en este filtro.</p>
        ) : (
          <ul className="task-list">
            {visibleTasks.map((task) => {
              const submission = task.submission;
              const graded = submission?.score != null;
              const overdue = isOverdue(task);
              const variant = graded ? 'success' : submission ? 'info' : overdue ? 'danger' : 'warning';
              const label = graded ? 'Calificada' : submission ? 'Entregada' : overdue ? 'Vencida' : 'Pendiente';
              const stateClass = graded ? 'is-graded' : submission ? 'is-submitted' : overdue ? 'is-overdue' : 'is-pending';

              return (
                <li className={`task-card ${stateClass}`} key={task.id}>
                  <div className="task-card__head">
                    <div>
                      <span className="task-card__course">{task.courseCode}-{task.sectionCode}</span>
                      <strong className="task-card__title">{task.title}</strong>
                    </div>
                    <Badge variant={variant} size="sm">{label}</Badge>
                  </div>
                  <p className="task-card__instructions">{task.instructions}</p>
                  <div className="task-card__meta">
                    <span>Entrega: {formatDate(task.dueDate)}</span>
                    <span>Puntaje: {task.maxScore}</span>
                    {submission && (
                      <span>
                        Enviada: {new Date(submission.submittedAt).toLocaleString('es-PE', {
                          dateStyle: 'medium',
                          timeStyle: 'short',
                        })}
                      </span>
                    )}
                  </div>

                  {submission?.late && (
                    <p className="task-card__late">Entrega registrada después de la fecha límite.</p>
                  )}

                  {graded && (
                    <div className="task-card__grade">
                      <span className="task-card__score">
                        <CheckCircle2 size={14} aria-hidden="true" />
                        {submission?.score} / {task.maxScore}
                      </span>
                      {submission?.feedback && (
                        <span className="task-card__feedback">{submission.feedback}</span>
                      )}
                    </div>
                  )}

                  {submission?.attachmentName && onDownloadSubmission && (
                    <div className="task-card__actions">
                      <Button
                        size="sm"
                        variant="ghost"
                        leftIcon={<Paperclip size={14} />}
                        onClick={() => onDownloadSubmission(submission)}
                        aria-label={`Descargar ${submission.attachmentName} de ${task.title}`}
                      >
                        {submission.attachmentName}
                      </Button>
                    </div>
                  )}

                  {!graded && onSubmit && (
                    <div className="task-card__actions">
                      <Button
                        size="sm"
                        variant={submission ? 'secondary' : 'primary'}
                        leftIcon={<ClipboardList size={14} />}
                        onClick={() => onSubmit(task)}
                        isLoading={submittingId === task.id}
                      >
                        {submission ? 'Actualizar entrega' : 'Entregar tarea'}
                      </Button>
                    </div>
                  )}
                </li>
              );
            })}
          </ul>
        )}
      </section>
    </div>
  );
};
