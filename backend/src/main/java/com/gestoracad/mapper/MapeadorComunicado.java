package com.gestoracad.mapper;

import com.gestoracad.dto.DtoComunicado;
import com.gestoracad.entity.Comunicado;
import org.springframework.stereotype.Component;

/**
 * Mapper de comunicados.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Component
public class MapeadorComunicado {

    public DtoComunicado toDto(Comunicado entity) {
        if (entity == null) {
            return null;
        }
        DtoComunicado dto = new DtoComunicado();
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
        dto.setMessage(entity.getMessage());
        dto.setType(entity.getType());
        dto.setPublishedBy(entity.getPublishedBy());
        dto.setPublishedAt(entity.getPublishedAt());
        return dto;
    }
}
