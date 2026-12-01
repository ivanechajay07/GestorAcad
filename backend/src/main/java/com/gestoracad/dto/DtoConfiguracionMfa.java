package com.gestoracad.dto;

import java.util.List;

/**
 * Datos de configuración MFA devueltos una única vez durante el setup.
 * El secreto queda pendiente hasta que el usuario confirme un código TOTP.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoConfiguracionMfa {

    private String secret;
    private String otpauthUri;
    private List<String> recoveryCodes;

    public DtoConfiguracionMfa() {
    }

    public DtoConfiguracionMfa(String secret, String otpauthUri, List<String> recoveryCodes) {
        this.secret = secret;
        this.otpauthUri = otpauthUri;
        this.recoveryCodes = recoveryCodes;
    }

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public String getOtpauthUri() {
        return otpauthUri;
    }

    public void setOtpauthUri(String otpauthUri) {
        this.otpauthUri = otpauthUri;
    }

    public List<String> getRecoveryCodes() {
        return recoveryCodes;
    }

    public void setRecoveryCodes(List<String> recoveryCodes) {
        this.recoveryCodes = recoveryCodes;
    }
}
