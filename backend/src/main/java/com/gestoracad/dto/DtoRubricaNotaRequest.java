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
 * Puntajes de rúbrica de un estudiante en una evaluación.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoRubricaNotaRequest {

    @NotEmpty(message = "Debes puntuar todos los criterios de la rúbrica")
    @Valid
    private List<Criterio> criteria = new ArrayList<>();

    @Size(max = 255, message = "La observación no puede exceder 255 caracteres")
    private String observation;

    public List<Criterio> getCriteria() {
        return criteria;
    }

    public void setCriteria(List<Criterio> criteria) {
        this.criteria = criteria;
    }

    public String getObservation() {
        return observation;
    }

    public void setObservation(String observation) {
        this.observation = observation;
    }

    /**
     * Puntaje de un criterio en escala 0-20.
     */
    public static class Criterio {

        @NotNull(message = "El criterio es obligatorio")
        private Long criterionId;

        @NotNull(message = "El puntaje del criterio es obligatorio")
        @DecimalMin(value = "0.00", message = "El puntaje no puede ser negativo")
        @DecimalMax(value = "20.00", message = "El puntaje no puede exceder 20")
        private BigDecimal score;

        public Long getCriterionId() {
            return criterionId;
        }

        public void setCriterionId(Long criterionId) {
            this.criterionId = criterionId;
        }

        public BigDecimal getScore() {
            return score;
        }

        public void setScore(BigDecimal score) {
            this.score = score;
        }
    }
}
