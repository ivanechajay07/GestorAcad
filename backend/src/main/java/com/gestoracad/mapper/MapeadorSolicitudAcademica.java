package com.gestoracad.mapper;

import com.gestoracad.dto.DtoSolicitudAcademica;
import com.gestoracad.entity.SolicitudAcademica;
import org.springframework.stereotype.Component;

/**
 * Mapper de solicitudes académicas.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Component
public class MapeadorSolicitudAcademica {

    public DtoSolicitudAcademica toDto(SolicitudAcademica entity) {
        if (entity == null) {
            return null;
        }
        DtoSolicitudAcademica dto = new DtoSolicitudAcademica();
        dto.setId(entity.getId());
        if (entity.getStudent() != null) {
            dto.setStudentId(entity.getStudent().getId());
            dto.setStudentCode(entity.getStudent().getCode());
            dto.setStudentName((entity.getStudent().getFirstName() + " "
                    + entity.getStudent().getLastName()).trim());
        }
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
        if (entity.getTargetSection() != null) {
            dto.setTargetSectionId(entity.getTargetSection().getId());
            dto.setTargetSectionCode(entity.getTargetSection().getCode());
            if (entity.getTargetSection().getCourse() != null) {
                dto.setTargetCourseCode(entity.getTargetSection().getCourse().getCode());
            }
        }
        dto.setType(entity.getType());
        dto.setReason(entity.getReason());
        dto.setStatus(entity.getStatus());
        dto.setResponse(entity.getResponse());
        dto.setResolvedBy(entity.getResolvedBy());
        dto.setResolvedAt(entity.getResolvedAt());
        dto.setCreatedAt(entity.getCreatedAt());
        return dto;
    }
}
