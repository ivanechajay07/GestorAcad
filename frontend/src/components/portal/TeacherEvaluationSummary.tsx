import { Star } from 'lucide-react';
import { Badge } from '../ui/Badge';
import { EmptyState } from '../ui/EmptyState';
import type { TeacherEvaluationDto } from '../../services/portalService';

interface TeacherEvaluationSummaryProps {
  evaluations: TeacherEvaluationDto[];
}

const CRITERIA = [
  { key: 'clarity', label: 'Claridad' },
  { key: 'mastery', label: 'Dominio' },
  { key: 'methodology', label: 'Metodología' },
  { key: 'treatment', label: 'Trato' },
  { key: 'punctuality', label: 'Puntualidad' },
] as const;

const formatDate = (value: string): string => {
  const date = new Date(value);
  return Number.isNaN(date.getTime())
    ? value
    : date.toLocaleDateString('es-PE', { day: '2-digit', month: 'short', year: 'numeric' });
};

/** Resumen anónimo de evaluaciones docentes de una sección. */
export const TeacherEvaluationSummary = ({ evaluations }: TeacherEvaluationSummaryProps) => {
  if (evaluations.length === 0) {
    return (
      <EmptyState
        compact
        icon={<Star size={22} />}
        title="Sin evaluaciones recibidas"
        description="Cuando los estudiantes registren su evaluación docente, aparecerá aquí de forma anónima."
      />
    );
  }

  const overall = evaluations.reduce((sum, item) => sum + item.average, 0) / evaluations.length;
  const criteriaAverages = CRITERIA.map((criterion) => ({
    ...criterion,
    value: evaluations.reduce((sum, item) => sum + item[criterion.key], 0) / evaluations.length,
  }));
  const comments = evaluations.filter((item) => item.comment);

  return (
    <div className="evaluation-summary">
      <div className="evaluation-summary__headline">
        <div className="evaluation-summary__score">
          <Star size={22} aria-hidden="true" />
          <strong>{overall.toFixed(2)}</strong>
          <span>/ 5</span>
        </div>
        <div>
          <strong>Evaluación general del curso</strong>
          <p>{evaluations.length} {evaluations.length === 1 ? 'respuesta anónima' : 'respuestas anónimas'}</p>
        </div>
        <Badge variant={overall >= 4 ? 'success' : overall >= 3 ? 'warning' : 'danger'} size="sm">
          {overall >= 4 ? 'Muy buena' : overall >= 3 ? 'Adecuada' : 'Por mejorar'}
        </Badge>
      </div>

      <div className="evaluation-summary__criteria">
        {criteriaAverages.map((criterion) => (
          <div className="evaluation-summary__criterion" key={criterion.key}>
            <span>{criterion.label}</span>
            <div
              className="evaluation-summary__bar"
              role="progressbar"
              aria-label={criterion.label}
              aria-valuemin={0}
              aria-valuemax={5}
              aria-valuenow={Number(criterion.value.toFixed(2))}
            >
              <span style={{ width: `${(criterion.value / 5) * 100}%` }} />
            </div>
            <strong>{criterion.value.toFixed(1)}</strong>
          </div>
        ))}
      </div>

      <div className="evaluation-summary__comments">
        <h4>Comentarios recibidos</h4>
        {comments.length === 0 ? (
          <p className="evaluation-summary__empty">Los estudiantes no dejaron comentarios.</p>
        ) : (
          <ul>
            {comments.map((evaluation) => (
              <li key={evaluation.id}>
                <p>{evaluation.comment}</p>
                <span>{formatDate(evaluation.evaluatedAt)}</span>
              </li>
            ))}
          </ul>
        )}
      </div>
    </div>
  );
};
