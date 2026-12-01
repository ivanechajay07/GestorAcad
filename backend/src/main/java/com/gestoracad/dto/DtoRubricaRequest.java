package com.gestoracad.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Solicitud para crear o reemplazar la rúbrica de una evaluación.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoRubricaRequest {

    @NotEmpty(message = "La rúbrica debe tener al menos un criterio")
    @Valid
    private List<Criterio> criteria = new ArrayList<>();

    public List<Criterio> getCriteria() {
        return criteria;
    }

    public void setCriteria(List<Criterio> criteria) {
        this.criteria = criteria;
    }

    /**
     * Criterio enviado por el docente.
     */
    public static class Criterio {

        @NotBlank(message = "El nombre del criterio es obligatorio")
        @Size(max = 150, message = "El nombre no puede exceder 150 caracteres")
        private String name;

        @Size(max = 500, message = "La descripción no puede exceder 500 caracteres")
        private String description;

        @Size(max = 150, message = "La competencia no puede exceder 150 caracteres")
        private String competency;

        @NotNull(message = "El peso del criterio es obligatorio")
        @DecimalMin(value = "0.00", message = "El peso no puede ser negativo")
        @DecimalMax(value = "100.00", message = "El peso no puede exceder 100")
        private BigDecimal weight;

        private Integer order;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public String getCompetency() {
            return competency;
        }

        public void setCompetency(String competency) {
            this.competency = competency;
        }

        public BigDecimal getWeight() {
            return weight;
        }

        public void setWeight(BigDecimal weight) {
            this.weight = weight;
        }

        public Integer getOrder() {
            return order;
        }

        public void setOrder(Integer order) {
            this.order = order;
        }
    }
}
