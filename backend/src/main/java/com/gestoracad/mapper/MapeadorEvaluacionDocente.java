package com.gestoracad.mapper;

import com.gestoracad.dto.DtoEvaluacionDocente;
import com.gestoracad.entity.EvaluacionDocente;
import org.springframework.stereotype.Component;

/**
 * Mapper de evaluaciones docentes.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Component
public class MapeadorEvaluacionDocente {

    public DtoEvaluacionDocente toDto(EvaluacionDocente entity) {
        if (entity == null) {
            return null;
        }
        DtoEvaluacionDocente dto = new DtoEvaluacionDocente();
        dto.setId(entity.getId());
        if (entity.getSection() != null) {
            dto.setSectionId(entity.getSection().getId());
            dto.setSectionCode(entity.getSection().getCode());
            if (entity.getSection().getPeriod() != null) {
                dto.setPeriodCode(entity.getSection().getPeriod().getCode());
            }
            if (entity.getSection().getCourse() != null) {
                dto.setCourseCode(entity.getSection().getCourse().getCode());
                dto.setCourseName(entity.getSection().getCourse().getName());
            }
        }
        if (entity.getTeacher() != null) {
            dto.setTeacherName((entity.getTeacher().getFirstName() + " "
                    + entity.getTeacher().getLastName()).trim());
        }
        dto.setClarity(entity.getClarity());
        dto.setMastery(entity.getMastery());
        dto.setMethodology(entity.getMethodology());
        dto.setTreatment(entity.getTreatment());
        dto.setPunctuality(entity.getPunctuality());
        dto.setAverage(entity.getAverage());
        dto.setComment(entity.getComment());
        dto.setEvaluatedAt(entity.getEvaluatedAt());
        return dto;
    }
}
