package com.gestoracad.service;

import com.gestoracad.dto.DtoConfiguracionMfa;
import com.gestoracad.dto.DtoEstadoMfa;
import com.gestoracad.dto.DtoRespuestaLogin;

/**
 * Servicio de autenticación multifactor (TOTP).
 * Gestiona el estado, el setup, la confirmación, la desactivación y la
 * verificación del desafío emitido durante el login.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public interface ServicioMfa {

    /** Indica si la cuenta tiene MFA activo. */
    DtoEstadoMfa status(String username);

    /**
     * Inicia o reinicia el setup de MFA. Devuelve el secreto, la URI otpauth y
     * los códigos de recuperación en claro (solo se muestran en esta llamada).
     * El MFA permanece pendiente hasta confirmar un código TOTP.
     */
    DtoConfiguracionMfa setup(String username);

    /** Confirma el setup con un código TOTP válido y activa MFA. */
    DtoEstadoMfa confirm(String username, String code);

    /** Desactiva MFA exigiendo la contraseña y un código TOTP o de recuperación. */
    DtoEstadoMfa disable(String username, String password, String code);

    /**
     * Completa el desafío MFA iniciado en el login y emite la sesión completa.
     *
     * @param mfaToken  token efímero tipo {@code mfa} devuelto por el login
     * @param code      código TOTP o código de recuperación de un solo uso
     * @param clientIp  IP del solicitante para auditoría
     * @param userAgent agente de usuario para auditoría
     */
    DtoRespuestaLogin verifyLogin(String mfaToken, String code, String clientIp, String userAgent);
}
