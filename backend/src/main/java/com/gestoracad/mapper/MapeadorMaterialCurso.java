package com.gestoracad.mapper;

import com.gestoracad.dto.DtoMaterial;
import com.gestoracad.entity.MaterialCurso;
import org.springframework.stereotype.Component;

/**
 * Mapper de materiales de curso.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Component
public class MapeadorMaterialCurso {

    public DtoMaterial toDto(MaterialCurso entity) {
        if (entity == null) {
            return null;
        }
        DtoMaterial dto = new DtoMaterial();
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
        dto.setDescription(entity.getDescription());
        dto.setLink(entity.getLink());
        dto.setPublishedBy(entity.getPublishedBy());
        dto.setPublishedAt(entity.getPublishedAt());
        dto.setAttachmentName(entity.getAttachmentName());
        dto.setAttachmentSize(entity.getAttachmentSize());
        return dto;
    }
}
