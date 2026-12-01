package com.gestoracad.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Calificación de una entrega.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoCalificacionEntrega {

    @NotNull(message = "La nota es obligatoria")
    @DecimalMin(value = "0.00", message = "La nota no puede ser negativa")
    @DecimalMax(value = "20.00", message = "La nota no puede exceder 20")
    private BigDecimal score;

    @Size(max = 1000, message = "La retroalimentación no puede exceder 1000 caracteres")
    private String feedback;

    public BigDecimal getScore() { return score; }
    public void setScore(BigDecimal score) { this.score = score; }
    public String getFeedback() { return feedback; }
    public void setFeedback(String feedback) { this.feedback = feedback; }
}
