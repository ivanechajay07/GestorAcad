package com.gestoracad.dto;

/**
 * Preferencias de notificación devueltas al cliente.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoPreferenciaNotificacion {

    private boolean emailEnabled;
    private boolean pushEnabled;

    public DtoPreferenciaNotificacion() {
    }

    public DtoPreferenciaNotificacion(boolean emailEnabled, boolean pushEnabled) {
        this.emailEnabled = emailEnabled;
        this.pushEnabled = pushEnabled;
    }

    public boolean isEmailEnabled() { return emailEnabled; }
    public void setEmailEnabled(boolean emailEnabled) { this.emailEnabled = emailEnabled; }
    public boolean isPushEnabled() { return pushEnabled; }
    public void setPushEnabled(boolean pushEnabled) { this.pushEnabled = pushEnabled; }
}
