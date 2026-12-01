package com.gestoracad.service;

import com.gestoracad.dto.DtoMensajeDirecto;
import com.gestoracad.dto.DtoLecturaMensaje;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Canal de eventos en tiempo real para la mensajería de los portales.
 */
public interface ServicioEventosMensajeria {

    SseEmitter subscribe();

    void publishToUser(Long userId, DtoMensajeDirecto message);

    void publishRead(Long userId, DtoLecturaMensaje receipt);
}
