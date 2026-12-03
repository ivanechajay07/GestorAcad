package com.gestoracad.service;

import com.gestoracad.dto.DtoHorarioDetalle;
import com.gestoracad.dto.DtoHorarioSeccion;

import java.util.List;

/**
 * Contrato de horarios estructurados por sección.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public interface ServicioHorarioSeccion {

    List<DtoHorarioSeccion> getSchedules(Long sectionId);

    DtoHorarioSeccion addSchedule(Long sectionId, DtoHorarioSeccion dto, String clientIp, String userAgent);

    void removeSchedule(Long sectionId, Long scheduleId, String clientIp, String userAgent);

    /**
     * Ocupación del docente en un periodo, con el detalle de cada sección.
     * Permite mostrar su disponibilidad real antes de asignar un nuevo bloque.
     */
    List<DtoHorarioDetalle> getTeacherSchedules(Long teacherId, Long periodId);

    /**
     * Revalida los bloques existentes de una sección cuando cambia su docente
     * o periodo, para evitar cruces silenciosos.
     */
    void validateSectionSchedules(Long sectionId, Long newTeacherId, Long newPeriodId, String newClassroom);
}
