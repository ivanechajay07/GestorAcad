package com.gestoracad.entity;

/**
 * Estado de un correo dentro de la cola de salida.
 */
public enum EstadoCorreoOutbox {
    PENDIENTE,
    ENVIADO,
    FALLIDO
}
