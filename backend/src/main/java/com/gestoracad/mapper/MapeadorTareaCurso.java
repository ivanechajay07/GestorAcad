package com.gestoracad.mapper;

import com.gestoracad.dto.DtoTarea;
import com.gestoracad.entity.TareaCurso;
import org.springframework.stereotype.Component;

/**
 * Mapper de tareas de curso.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Component
public class MapeadorTareaCurso {

    public DtoTarea toDto(TareaCurso entity) {
        if (entity == null) {
            return null;
        }
        DtoTarea dto = new DtoTarea();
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
        dto.setTitle(entity.getTitle());
        dto.setInstructions(entity.getInstructions());
        dto.setDueDate(entity.getDueDate());
        dto.setMaxScore(entity.getMaxScore());
        dto.setPublishedBy(entity.getPublishedBy());
        dto.setPublishedAt(entity.getPublishedAt());
        return dto;
    }
}
