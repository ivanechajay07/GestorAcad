package com.gestoracad.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Datos para registrar una solicitud académica.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoSolicitudRequest {

    @NotBlank(message = "El tipo de solicitud es obligatorio")
    @Pattern(regexp = "CAMBIO_SECCION|RETIRO_CURSO|OTRO", message = "Tipo de solicitud inválido")
    private String type;

    private Long sectionId;

    @NotBlank(message = "El motivo de la solicitud es obligatorio")
    @Size(max = 1000, message = "El motivo no puede exceder 1000 caracteres")
    private String reason;

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public Long getSectionId() { return sectionId; }
    public void setSectionId(Long sectionId) { this.sectionId = sectionId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
