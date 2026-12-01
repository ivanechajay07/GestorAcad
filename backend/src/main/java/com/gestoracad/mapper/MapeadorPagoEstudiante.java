package com.gestoracad.mapper;

import com.gestoracad.dto.DtoPagoEstudiante;
import com.gestoracad.entity.PagoEstudiante;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Mapper de pagos del estudiante.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Component
public class MapeadorPagoEstudiante {

    public DtoPagoEstudiante toDto(PagoEstudiante entity) {
        if (entity == null) {
            return null;
        }
        DtoPagoEstudiante dto = new DtoPagoEstudiante();
        dto.setId(entity.getId());
        if (entity.getStudent() != null) {
            dto.setStudentId(entity.getStudent().getId());
            dto.setStudentCode(entity.getStudent().getCode());
        }
        if (entity.getPeriod() != null) {
            dto.setPeriodId(entity.getPeriod().getId());
            dto.setPeriodCode(entity.getPeriod().getCode());
        }
        dto.setConcept(entity.getConcept());
        dto.setAmount(entity.getAmount());
        dto.setDueDate(entity.getDueDate());
        dto.setStatus(entity.getStatus());
        dto.setPaidAt(entity.getPaidAt());
        dto.setMethod(entity.getMethod());
        dto.setReference(entity.getReference());
        dto.setOverdue("PENDIENTE".equals(entity.getStatus())
                && entity.getDueDate() != null
                && entity.getDueDate().isBefore(LocalDate.now()));
        return dto;
    }

    /**
     * Copia los campos editables del DTO a la entidad. Las relaciones
     * (estudiante y periodo) se resuelven en la capa de servicio.
     */
    public void updateEntity(PagoEstudiante entity, DtoPagoEstudiante dto) {
        entity.setConcept(dto.getConcept());
        entity.setAmount(dto.getAmount());
        entity.setDueDate(dto.getDueDate());
        entity.setStatus(dto.getStatus());
        entity.setPaidAt(dto.getPaidAt());
        entity.setMethod(dto.getMethod());
        entity.setReference(dto.getReference());
    }
}
