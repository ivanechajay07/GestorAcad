package com.gestoracad.mapper;

import com.gestoracad.dto.DtoEntregaTarea;
import com.gestoracad.entity.EntregaTarea;
import org.springframework.stereotype.Component;

/**
 * Mapper de entregas de tareas.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Component
public class MapeadorEntregaTarea {

    public DtoEntregaTarea toDto(EntregaTarea entity) {
        if (entity == null) {
            return null;
        }
        DtoEntregaTarea dto = new DtoEntregaTarea();
        dto.setId(entity.getId());
        if (entity.getTask() != null) {
            dto.setTaskId(entity.getTask().getId());
            dto.setTaskTitle(entity.getTask().getTitle());
            dto.setTaskMaxScore(entity.getTask().getMaxScore());
            if (entity.getTask().getDueDate() != null) {
                dto.setTaskDueDate(entity.getTask().getDueDate().atTime(23, 59));
            }
            if (entity.getTask().getSection() != null) {
                dto.setSectionId(entity.getTask().getSection().getId());
                dto.setSectionCode(entity.getTask().getSection().getCode());
                if (entity.getTask().getSection().getCourse() != null) {
                    dto.setCourseCode(entity.getTask().getSection().getCourse().getCode());
                    dto.setCourseName(entity.getTask().getSection().getCourse().getName());
                }
            }
        }
        if (entity.getStudent() != null) {
            dto.setStudentId(entity.getStudent().getId());
            dto.setStudentCode(entity.getStudent().getCode());
            dto.setStudentName((entity.getStudent().getFirstName() + " "
                    + entity.getStudent().getLastName()).trim());
        }
        dto.setContent(entity.getContent());
        dto.setLink(entity.getLink());
        dto.setSubmittedAt(entity.getSubmittedAt());
        if (entity.getTask() != null && entity.getTask().getDueDate() != null
                && entity.getSubmittedAt() != null) {
            dto.setLate(entity.getSubmittedAt().toLocalDate().isAfter(entity.getTask().getDueDate()));
        }
        dto.setScore(entity.getScore());
        dto.setFeedback(entity.getFeedback());
        dto.setGradedBy(entity.getGradedBy());
        dto.setGradedAt(entity.getGradedAt());
        dto.setAttachmentName(entity.getAttachmentName());
        dto.setAttachmentSize(entity.getAttachmentSize());
        return dto;
    }
}
