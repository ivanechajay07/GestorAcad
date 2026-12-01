package com.gestoracad.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public class DtoCambioNotaRequest {

    @NotNull(message = "La nueva nota es obligatoria")
    @DecimalMin(value = "0.00", message = "La nota no puede ser negativa")
    @DecimalMax(value = "20.00", message = "La nota no puede exceder 20")
    private BigDecimal newScore;

    @NotBlank(message = "El motivo es obligatorio")
    @Size(max = 1000, message = "El motivo no puede exceder 1000 caracteres")
    private String reason;

    public BigDecimal getNewScore() { return newScore; }
    public void setNewScore(BigDecimal newScore) { this.newScore = newScore; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
