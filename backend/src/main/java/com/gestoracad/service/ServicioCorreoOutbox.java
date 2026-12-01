package com.gestoracad.service;

/**
 * Cola de salida de correos. Desacopla las notificaciones del portal del envío
 * SMTP real y permite reintentar sin bloquear la operación que originó el aviso.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public interface ServicioCorreoOutbox {

    /**
     * Registra un correo como pendiente de envío.
     *
     * @return {@code true} si el correo quedó encolado; {@code false} si faltan
     *         datos mínimos (por ejemplo, destinatario vacío).
     */
    boolean encolar(String destinatario, String asunto, String mensaje, String enlace);

    /**
     * Procesa un lote de correos pendientes o fallidos con reintentos
     * disponibles.
     *
     * @return cantidad de correos enviados correctamente en esta pasada
     */
    int procesarPendientes();
}
