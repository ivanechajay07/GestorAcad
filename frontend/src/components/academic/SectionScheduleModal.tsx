import React, { useCallback, useEffect, useState } from 'react';
import { Select } from '../ui/Select';
import { Button } from '../ui/Button';
import { LoadingSpinner } from '../ui/LoadingSpinner';
import { useConfirm } from '../../contexts/ConfirmContext';
import { useToast } from '../../contexts/ToastContext';
import { academicService } from '../../services/academicService';
import type { ScheduleDto, SectionDto, TeacherScheduleDto } from '../../services/academicService';
import {
  AcademicField,
  AcademicModal,
  academicErrMsg,
  academicInputStyle,
} from './AcademicUi';
import { CalendarClock, Plus, Trash2 } from 'lucide-react';

interface Props {
  section: SectionDto;
  onClose: () => void;
  onChanged: () => void;
}

const DAYS = ['LUNES', 'MARTES', 'MIERCOLES', 'JUEVES', 'VIERNES', 'SABADO', 'DOMINGO'];

export const SectionScheduleModal: React.FC<Props> = ({ section, onClose, onChanged }) => {
  const toast = useToast();
  const { confirm } = useConfirm();
  const [schedules, setSchedules] = useState<ScheduleDto[]>([]);
  const [teacherSchedules, setTeacherSchedules] = useState<TeacherScheduleDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);
  const [form, setForm] = useState<ScheduleDto>({
    day: 'LUNES',
    startTime: '08:00',
    endTime: '10:00',
    classroom: section.classroom ?? '',
  });

  const reload = useCallback(async () => {
    if (!section.id) return;
    setLoading(true);
    try {
      const res = await academicService.getSchedules(section.id);
      setSchedules(res.data);
    } catch (err) {
      toast.error(academicErrMsg(err, 'No se pudieron cargar los horarios'));
    } finally {
      setLoading(false);
    }
  }, [section.id, toast]);

  useEffect(() => {
    reload();
  }, [reload]);

  useEffect(() => {
    if (!section.teacherId || !section.periodId) {
      setTeacherSchedules([]);
      return;
    }
    let active = true;
    academicService
      .getTeacherSchedules(section.teacherId, section.periodId)
      .then((response) => {
        if (active) setTeacherSchedules(response.data);
      })
      .catch(() => {
        if (active) setTeacherSchedules([]);
      });
    return () => {
      active = false;
    };
  }, [section.teacherId, section.periodId]);

  const overlaps = (firstStart: string, firstEnd: string, secondStart: string, secondEnd: string) =>
    firstStart < secondEnd && firstEnd > secondStart;

  const timeValue = (value: string) => value.slice(0, 5);
  const invalidRange = !form.startTime || !form.endTime || form.endTime <= form.startTime;
  const ownConflict = schedules.find((schedule) =>
    schedule.day === form.day
    && overlaps(timeValue(form.startTime), timeValue(form.endTime),
      timeValue(schedule.startTime), timeValue(schedule.endTime))
  );
  const teacherConflict = teacherSchedules.find((schedule) =>
    schedule.sectionId !== section.id
    && schedule.day === form.day
    && overlaps(timeValue(form.startTime), timeValue(form.endTime),
      timeValue(schedule.startTime), timeValue(schedule.endTime))
  );
  const validationError = invalidRange
    ? 'La hora de fin debe ser posterior a la hora de inicio.'
    : ownConflict
      ? `La sección ya tiene un bloque el ${form.day} de ${timeValue(ownConflict.startTime)} a ${timeValue(ownConflict.endTime)}.`
      : teacherConflict
        ? `El docente ya tiene ${teacherConflict.courseCode}-${teacherConflict.sectionCode} el ${form.day} de ${timeValue(teacherConflict.startTime)} a ${timeValue(teacherConflict.endTime)}.`
        : null;

  const handleAdd = async (event: React.FormEvent) => {
    event.preventDefault();
    if (!section.id) return;
    if (validationError) {
      setFormError(validationError);
      return;
    }
    setSaving(true);
    setFormError(null);
    try {
      await academicService.addSchedule(section.id, form);
      toast.success('Bloque horario agregado.');
      setForm({ day: 'LUNES', startTime: '08:00', endTime: '10:00', classroom: section.classroom ?? '' });
      await reload();
      onChanged();
    } catch (err) {
      const message = academicErrMsg(err, 'No se pudo agregar el horario');
      setFormError(message);
      toast.error(message);
    } finally {
      setSaving(false);
    }
  };

  const handleRemove = async (schedule: ScheduleDto) => {
    if (!section.id || !schedule.id) return;
    const ok = await confirm({
      title: 'Retirar bloque horario',
      message: `¿Retirar el bloque del ${schedule.day} de ${timeValue(schedule.startTime)} a ${timeValue(schedule.endTime)}?`,
      confirmLabel: 'Retirar',
      variant: 'danger',
    });
    if (!ok) return;
    try {
      await academicService.removeSchedule(section.id, schedule.id);
      toast.success('Bloque horario retirado.');
      await reload();
      onChanged();
    } catch (err) {
      toast.error(academicErrMsg(err, 'No se pudo retirar el horario'));
    }
  };

  const sortedSchedules = [...schedules].sort((first, second) =>
    DAYS.indexOf(first.day) - DAYS.indexOf(second.day)
    || first.startTime.localeCompare(second.startTime)
  );
  const teacherBlocks = teacherSchedules.filter((schedule) => schedule.sectionId !== section.id);

  const isScheduleDirty =
    form.day !== 'LUNES'
    || form.startTime !== '08:00'
    || form.endTime !== '10:00'
    || (form.classroom ?? '') !== (section.classroom ?? '');

  return (
    <AcademicModal
      title={`Horario · ${section.courseCode}-${section.code}`}
      subtitle={`${section.courseName} · ${section.periodCode}`}
      icon={<CalendarClock size={20} color="var(--accent-cyan)" />}
      maxWidth="720px"
      isDirty={isScheduleDirty}
      onClose={onClose}
    >
      {loading ? (
        <LoadingSpinner message="Cargando horarios..." />
      ) : (
        <>
          <div className="data-table-wrap" role="region" aria-label="Horario de la sección" tabIndex={0} style={{ marginBottom: '16px' }}>
            <table className="data-table data-table--stack">
              <colgroup>
              <col style={{ width: '18%' }} />
              <col style={{ width: '15%' }} />
              <col style={{ width: '15%' }} />
              <col style={{ width: '30%' }} />
              <col style={{ width: '22%' }} />
              </colgroup>
              <thead>
                <tr><th>Día</th><th>Inicio</th><th>Fin</th><th>Aula</th><th>Acciones</th></tr>
              </thead>
              <tbody>
                {sortedSchedules.map((schedule) => (
                  <tr key={schedule.id}>
                    <td>{schedule.day}</td>
                    <td className="cell-mono">{schedule.startTime?.slice(0, 5)}</td>
                    <td className="cell-mono">{schedule.endTime?.slice(0, 5)}</td>
                    <td>{schedule.classroom || '—'}</td>
                    <td>
                      <button
                        type="button"
                        className="action-btn danger"
                        title="Retirar"
                        aria-label={`Retirar ${schedule.day}`}
                        onClick={() => handleRemove(schedule)}
                      >
                        <Trash2 size={15} />
                      </button>
                    </td>
                  </tr>
                ))}
                {schedules.length === 0 && (
                  <tr><td colSpan={5} style={{ color: 'var(--text-muted)' }}>La sección no tiene bloques horarios.</td></tr>
                )}
              </tbody>
            </table>
          </div>

          {section.teacherId && (
            <div className="schedule-teacher-usage">
              <div className="schedule-teacher-usage__head">
                <strong>Ocupación del docente</strong>
                <span>{section.teacherName ?? 'Docente asignado'}</span>
              </div>
              {teacherBlocks.length === 0 ? (
                <p className="schedule-teacher-usage__empty">
                  Sin otros bloques registrados en este periodo: el docente está disponible en
                  las franjas libres.
                </p>
              ) : (
                <ul className="schedule-teacher-usage__list">
                  {teacherBlocks.map((block) => (
                    <li key={block.id}>
                      <span>{block.day}</span>
                      <strong>{timeValue(block.startTime)}–{timeValue(block.endTime)}</strong>
                      <span>{block.courseCode}-{block.sectionCode}</span>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          )}

          <form onSubmit={handleAdd} style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(130px, 1fr))', gap: '10px', alignItems: 'end' }}>
            <AcademicField label="Día" required valid={Boolean(form.day)}>
              <Select style={academicInputStyle} value={form.day} onChange={(e) => setForm({ ...form, day: e.target.value })}>
                {DAYS.map((day) => <option key={day} value={day}>{day}</option>)}
              </Select>
            </AcademicField>
            <AcademicField label="Inicio" htmlFor="schedule-start" required valid={Boolean(form.startTime)}>
              <input id="schedule-start" style={academicInputStyle} type="time" required value={form.startTime} onChange={(e) => setForm({ ...form, startTime: e.target.value })} />
            </AcademicField>
            <AcademicField label="Fin" htmlFor="schedule-end" required valid={Boolean(form.endTime) && form.endTime > form.startTime}>
              <input id="schedule-end" style={academicInputStyle} type="time" required value={form.endTime} onChange={(e) => setForm({ ...form, endTime: e.target.value })} />
            </AcademicField>
            <AcademicField label="Aula" htmlFor="schedule-room" optional valid={(form.classroom ?? '').trim().length > 0}>
              <input id="schedule-room" style={academicInputStyle} value={form.classroom ?? ''} onChange={(e) => setForm({ ...form, classroom: e.target.value })} />
            </AcademicField>
            {(formError || validationError) && (
              <p className="form-error" role="alert" style={{ gridColumn: '1 / -1', margin: 0 }}>
                {formError ?? validationError}
              </p>
            )}
            <Button
              type="submit"
              size="sm"
              isLoading={saving}
              disabled={Boolean(validationError)}
              leftIcon={<Plus size={15} />}
            >
              Agregar
            </Button>
          </form>
        </>
      )}
    </AcademicModal>
  );
};
