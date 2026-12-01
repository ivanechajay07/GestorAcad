import React, { useMemo, useState } from 'react';
import { Star } from 'lucide-react';
import { Button } from '../ui/Button';
import { EmptyState } from '../ui/EmptyState';
import { Modal } from '../ui/Modal';
import { academicInputStyle } from '../academic/AcademicUi';
import type { PortalCourseDto, TeacherEvaluationDto, TeacherEvaluationPayload } from '../../services/portalService';

interface TeacherEvaluationPanelProps {
  courses: PortalCourseDto[];
  evaluations: TeacherEvaluationDto[];
  savingSectionId: number | null;
  onSave: (sectionId: number, payload: TeacherEvaluationPayload) => Promise<string | null>;
}

const CRITERIA = [
  { key: 'clarity', label: 'Claridad al explicar' },
  { key: 'mastery', label: 'Dominio del tema' },
  { key: 'methodology', label: 'Metodología de enseñanza' },
  { key: 'treatment', label: 'Trato y respeto' },
  { key: 'punctuality', label: 'Puntualidad' },
] as const;

type CriterionKey = typeof CRITERIA[number]['key'];

/** Evaluación docente de los cursos del estudiante. */
export const TeacherEvaluationPanel = ({
  courses,
  evaluations,
  savingSectionId,
  onSave,
}: TeacherEvaluationPanelProps) => {
  const [course, setCourse] = useState<PortalCourseDto | null>(null);
  const [scores, setScores] = useState<Record<CriterionKey, number>>({
    clarity: 4,
    mastery: 4,
    methodology: 4,
    treatment: 4,
    punctuality: 4,
  });
  const [comment, setComment] = useState('');
  const [error, setError] = useState<string | null>(null);

  const bySection = useMemo(() => {
    const map = new Map<number, TeacherEvaluationDto>();
    evaluations.forEach((evaluation) => map.set(evaluation.sectionId, evaluation));
    return map;
  }, [evaluations]);

  const open = (selected: PortalCourseDto) => {
    const current = bySection.get(selected.sectionId);
    setCourse(selected);
    setScores({
      clarity: current?.clarity ?? 4,
      mastery: current?.mastery ?? 4,
      methodology: current?.methodology ?? 4,
      treatment: current?.treatment ?? 4,
      punctuality: current?.punctuality ?? 4,
    });
    setComment(current?.comment ?? '');
    setError(null);
  };

  const submit = async (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!course) return;
    const result = await onSave(course.sectionId, {
      ...scores,
      comment: comment.trim() || undefined,
    });
    if (result) {
      setError(result);
      return;
    }
    setCourse(null);
  };

  if (courses.length === 0) {
    return (
      <EmptyState
        compact
        icon={<Star size={22} />}
        title="Sin cursos para evaluar"
        description="Cuando tengas cursos matriculados con docente asignado, podrás registrar tu evaluación."
      />
    );
  }

  return (
    <div className="teacher-evaluation">
      <ul className="teacher-evaluation-list">
        {courses.map((item) => {
          const evaluation = bySection.get(item.sectionId);
          return (
            <li className="teacher-evaluation-card" key={item.sectionId}>
              <div className="teacher-evaluation-card__body">
                <span className="teacher-evaluation-card__course">
                  {item.courseCode}-{item.sectionCode} · {item.courseName}
                </span>
                <strong>{item.teacherName ?? 'Docente de la sección'}</strong>
                {evaluation ? (
                  <span className="teacher-evaluation-card__score">
                    <Star size={14} aria-hidden="true" />
                    {evaluation.average.toFixed(2)} / 5 · registrada el{' '}
                    {new Date(evaluation.evaluatedAt).toLocaleDateString('es-PE')}
                  </span>
                ) : (
                  <span className="teacher-evaluation-card__pending">Pendiente de evaluar</span>
                )}
                {evaluation?.comment && (
                  <p className="teacher-evaluation-card__comment">“{evaluation.comment}”</p>
                )}
              </div>
              <Button
                size="sm"
                variant={evaluation ? 'secondary' : 'primary'}
                onClick={() => open(item)}
                isLoading={savingSectionId === item.sectionId}
              >
                {evaluation ? 'Actualizar evaluación' : 'Evaluar docente'}
              </Button>
            </li>
          );
        })}
      </ul>

      {course && (
        <Modal
          title={bySection.has(course.sectionId) ? 'Actualizar evaluación' : 'Evaluar docente'}
          subtitle={`${course.courseCode}-${course.sectionCode} · ${course.teacherName ?? course.courseName}`}
          icon={<Star size={20} />}
          maxWidth="620px"
          onClose={() => setCourse(null)}
        >
          <form className="modal-form" onSubmit={submit}>
            <div className="evaluation-criteria">
              {CRITERIA.map((criterion) => (
                <div className="evaluation-criterion" key={criterion.key}>
                  <span>{criterion.label}</span>
                  <div
                    className="evaluation-stars"
                    role="radiogroup"
                    aria-label={criterion.label}
                  >
                    {[1, 2, 3, 4, 5].map((value) => (
                      <button
                        type="button"
                        key={value}
                        role="radio"
                        aria-checked={scores[criterion.key] === value}
                        aria-label={`${criterion.label}: ${value} de 5`}
                        className={`evaluation-star${scores[criterion.key] >= value ? ' is-active' : ''}`}
                        onClick={() => setScores((current) => ({ ...current, [criterion.key]: value }))}
                      >
                        <Star size={20} aria-hidden="true" />
                      </button>
                    ))}
                  </div>
                </div>
              ))}
            </div>

            <div className="field">
              <label className="field-label" htmlFor="evaluation-comment">Comentario (opcional)</label>
              <textarea
                id="evaluation-comment"
                style={{ ...academicInputStyle, minHeight: '90px', resize: 'vertical' }}
                value={comment}
                onChange={(event) => setComment(event.target.value)}
                maxLength={1000}
                rows={3}
                placeholder="Comparte una sugerencia constructiva para el docente."
              />
              <span className="field-hint">{comment.length}/1000 caracteres</span>
            </div>

            {error && <p className="form-error" role="alert">{error}</p>}

            <div className="modal-form-footer">
              <Button type="button" variant="secondary" onClick={() => setCourse(null)}>
                Cancelar
              </Button>
              <Button type="submit" isLoading={savingSectionId === course.sectionId}>
                Guardar evaluación
              </Button>
            </div>
          </form>
        </Modal>
      )}
    </div>
  );
};
