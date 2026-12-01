package com.gestoracad.service;

/**
 * Envío opcional de notificaciones por correo. Si no hay SMTP configurado o la
 * función está deshabilitada, el método devuelve {@code false} sin afectar la
 * notificación persistente.
 */
public interface ServicioCorreo {

    boolean enviar(String destinatario, String asunto, String mensaje, String enlace);

    /**
     * Indica si el envío real está configurado (SMTP presente y función activa).
     * El outbox lo usa para no consumir reintentos mientras el correo está
     * deshabilitado.
     */
    default boolean estaHabilitado() {
        return true;
    }
}
