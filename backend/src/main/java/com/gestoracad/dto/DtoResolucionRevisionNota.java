package com.gestoracad.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Respuesta del docente a una revisión de nota solicitada por el estudiante.
 */
public class DtoResolucionRevisionNota {

    @NotNull(message = "Debes indicar si se aprueba o rechaza")
    private Boolean approve;

    private BigDecimal newScore;

    @Size(max = 500, message = "La respuesta no puede exceder 500 caracteres")
    private String response;

    public Boolean getApprove() { return approve; }
    public void setApprove(Boolean approve) { this.approve = approve; }
    public BigDecimal getNewScore() { return newScore; }
    public void setNewScore(BigDecimal newScore) { this.newScore = newScore; }
    public String getResponse() { return response; }
    public void setResponse(String response) { this.response = response; }
}
