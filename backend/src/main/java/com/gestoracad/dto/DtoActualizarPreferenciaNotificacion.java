package com.gestoracad.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Petición para actualizar las preferencias de notificación del usuario
 * autenticado.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoActualizarPreferenciaNotificacion {

    @NotNull(message = "La preferencia de correo es obligatoria")
    private Boolean emailEnabled;

    @NotNull(message = "La preferencia de push es obligatoria")
    private Boolean pushEnabled;

    public Boolean getEmailEnabled() { return emailEnabled; }
    public void setEmailEnabled(Boolean emailEnabled) { this.emailEnabled = emailEnabled; }
    public Boolean getPushEnabled() { return pushEnabled; }
    public void setPushEnabled(Boolean pushEnabled) { this.pushEnabled = pushEnabled; }
}
