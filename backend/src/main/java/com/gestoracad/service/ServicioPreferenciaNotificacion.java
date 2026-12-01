package com.gestoracad.service;

import com.gestoracad.dto.DtoPreferenciaNotificacion;

/**
 * Preferencias de notificación del usuario autenticado.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public interface ServicioPreferenciaNotificacion {

    /**
     * Devuelve las preferencias del usuario. Si todavía no existen, devuelve
     * los valores por defecto (correo y push habilitados) sin persistirlos.
     */
    DtoPreferenciaNotificacion obtener();

    /**
     * Crea o actualiza las preferencias del usuario autenticado.
     */
    DtoPreferenciaNotificacion actualizar(boolean emailEnabled, boolean pushEnabled);
}
