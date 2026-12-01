package com.gestoracad.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Cambios por lote del libro de notas. Una celda con {@code score = null}
 * limpia la nota (soft delete).
 */
public class DtoGuardarLibroNotas {

    @NotEmpty(message = "No hay cambios para guardar")
    @Size(max = 2000, message = "Máximo 2000 celdas por solicitud")
    @Valid
    private List<CambioNota> changes = new ArrayList<>();

    public List<CambioNota> getChanges() { return changes; }
    public void setChanges(List<CambioNota> changes) { this.changes = changes; }

    public static class CambioNota {
        @NotNull(message = "La evaluación es obligatoria")
        private Long evaluationId;

        @NotNull(message = "El estudiante es obligatorio")
        private Long studentId;

        @DecimalMin(value = "0.00", message = "La nota no puede ser negativa")
        @DecimalMax(value = "20.00", message = "La nota no puede exceder 20")
        private BigDecimal score;

        @Size(max = 255, message = "La observación no puede exceder 255 caracteres")
        private String observation;

        public Long getEvaluationId() { return evaluationId; }
        public void setEvaluationId(Long evaluationId) { this.evaluationId = evaluationId; }
        public Long getStudentId() { return studentId; }
        public void setStudentId(Long studentId) { this.studentId = studentId; }
        public BigDecimal getScore() { return score; }
        public void setScore(BigDecimal score) { this.score = score; }
        public String getObservation() { return observation; }
        public void setObservation(String observation) { this.observation = observation; }
    }
}
