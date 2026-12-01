package com.gestoracad.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Motivo para reabrir un acta cerrada.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoReaperturaActa {

    @NotBlank(message = "El motivo de la reapertura es obligatorio")
    @Size(max = 500, message = "El motivo no puede exceder 500 caracteres")
    private String reason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
