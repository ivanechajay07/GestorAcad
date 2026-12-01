package com.gestoracad.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Solicitud pública para completar el desafío MFA iniciado en el login.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoVerificarMfa {

    @NotBlank(message = "El token MFA es obligatorio")
    private String mfaToken;

    @NotBlank(message = "El código MFA es obligatorio")
    private String code;

    public DtoVerificarMfa() {
    }

    public String getMfaToken() {
        return mfaToken;
    }

    public void setMfaToken(String mfaToken) {
        this.mfaToken = mfaToken;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }
}
