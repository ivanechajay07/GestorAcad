package com.gestoracad.dto;

import com.gestoracad.security.ContrasenaSegura;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * DTO de solicitud para restablecer la contraseña con un token de un solo uso.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public class DtoRestablecerContrasena {

    @NotBlank(message = "El token de recuperación es obligatorio")
    @Size(max = 200, message = "El token de recuperación no es válido")
    private String token;

    @NotBlank(message = "La nueva contraseña es obligatoria")
    @ContrasenaSegura
    private String nuevaContrasena;

    public DtoRestablecerContrasena() {
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getNuevaContrasena() {
        return nuevaContrasena;
    }

    public void setNuevaContrasena(String nuevaContrasena) {
        this.nuevaContrasena = nuevaContrasena;
    }
}
