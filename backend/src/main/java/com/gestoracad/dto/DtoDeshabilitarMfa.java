package com.gestoracad.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Solicitud para desactivar MFA. Exige la contraseña actual y un código TOTP o
 * de recuperación válido.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoDeshabilitarMfa {

    @NotBlank(message = "La contraseña es obligatoria")
    private String password;

    @NotBlank(message = "El código MFA es obligatorio")
    private String code;

    public DtoDeshabilitarMfa() {
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }
}
