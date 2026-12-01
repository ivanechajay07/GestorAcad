package com.gestoracad.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Datos para publicar una tarea.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoTareaRequest {

    @NotBlank(message = "El título es obligatorio")
    @Size(max = 150, message = "El título no puede exceder 150 caracteres")
    private String title;

    @NotBlank(message = "Las instrucciones son obligatorias")
    @Size(max = 1500, message = "Las instrucciones no pueden exceder 1500 caracteres")
    private String instructions;

    @NotNull(message = "La fecha límite es obligatoria")
    private LocalDate dueDate;

    @NotNull(message = "El puntaje máximo es obligatorio")
    @DecimalMin(value = "0.01", message = "El puntaje máximo debe ser mayor a 0")
    @DecimalMax(value = "20.00", message = "El puntaje máximo no puede exceder 20")
    private BigDecimal maxScore;

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getInstructions() { return instructions; }
    public void setInstructions(String instructions) { this.instructions = instructions; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public BigDecimal getMaxScore() { return maxScore; }
    public void setMaxScore(BigDecimal maxScore) { this.maxScore = maxScore; }
}
