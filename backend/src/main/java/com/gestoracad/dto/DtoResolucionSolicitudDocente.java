package com.gestoracad.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class DtoResolucionSolicitudDocente {

    @NotNull(message = "Debes indicar si se aprueba o rechaza")
    private Boolean approve;

    @Size(max = 500, message = "La respuesta no puede exceder 500 caracteres")
    private String response;

    public Boolean getApprove() { return approve; }
    public void setApprove(Boolean approve) { this.approve = approve; }
    public String getResponse() { return response; }
    public void setResponse(String response) { this.response = response; }
}
