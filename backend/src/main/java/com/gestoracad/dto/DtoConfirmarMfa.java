package com.gestoracad.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Solicitud para confirmar el setup de MFA con un código TOTP.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoConfirmarMfa {

    @NotBlank(message = "El código MFA es obligatorio")
    private String code;

    public DtoConfirmarMfa() {
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }
}
