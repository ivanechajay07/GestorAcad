package com.gestoracad.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Datos para evaluar el desempeño de un docente.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoEvaluacionDocenteRequest {

    @NotNull(message = "La claridad es obligatoria")
    @Min(value = 1, message = "La claridad debe estar entre 1 y 5")
    @Max(value = 5, message = "La claridad debe estar entre 1 y 5")
    private Integer clarity;

    @NotNull(message = "El dominio es obligatorio")
    @Min(value = 1, message = "El dominio debe estar entre 1 y 5")
    @Max(value = 5, message = "El dominio debe estar entre 1 y 5")
    private Integer mastery;

    @NotNull(message = "La metodología es obligatoria")
    @Min(value = 1, message = "La metodología debe estar entre 1 y 5")
    @Max(value = 5, message = "La metodología debe estar entre 1 y 5")
    private Integer methodology;

    @NotNull(message = "El trato es obligatorio")
    @Min(value = 1, message = "El trato debe estar entre 1 y 5")
    @Max(value = 5, message = "El trato debe estar entre 1 y 5")
    private Integer treatment;

    @NotNull(message = "La puntualidad es obligatoria")
    @Min(value = 1, message = "La puntualidad debe estar entre 1 y 5")
    @Max(value = 5, message = "La puntualidad debe estar entre 1 y 5")
    private Integer punctuality;

    @Size(max = 1000, message = "El comentario no puede exceder 1000 caracteres")
    private String comment;

    public Integer getClarity() { return clarity; }
    public void setClarity(Integer clarity) { this.clarity = clarity; }
    public Integer getMastery() { return mastery; }
    public void setMastery(Integer mastery) { this.mastery = mastery; }
    public Integer getMethodology() { return methodology; }
    public void setMethodology(Integer methodology) { this.methodology = methodology; }
    public Integer getTreatment() { return treatment; }
    public void setTreatment(Integer treatment) { this.treatment = treatment; }
    public Integer getPunctuality() { return punctuality; }
    public void setPunctuality(Integer punctuality) { this.punctuality = punctuality; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
}
