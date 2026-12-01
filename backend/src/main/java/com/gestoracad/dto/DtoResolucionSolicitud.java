package com.gestoracad.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Resolución administrativa de una solicitud académica.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoResolucionSolicitud {

    @NotBlank(message = "El estado de la resolución es obligatorio")
    @Pattern(regexp = "APROBADA|RECHAZADA", message = "Estado de resolución inválido")
    private String status;

    @Size(max = 1000, message = "La respuesta no puede exceder 1000 caracteres")
    private String response;

    private Long targetSectionId;

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getResponse() { return response; }
    public void setResponse(String response) { this.response = response; }
    public Long getTargetSectionId() { return targetSectionId; }
    public void setTargetSectionId(Long targetSectionId) { this.targetSectionId = targetSectionId; }
}
