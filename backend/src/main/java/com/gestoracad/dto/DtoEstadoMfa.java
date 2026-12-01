package com.gestoracad.dto;

/**
 * Estado de la autenticación multifactor de la cuenta autenticada.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoEstadoMfa {

    private boolean enabled;

    public DtoEstadoMfa() {
    }

    public DtoEstadoMfa(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
}
