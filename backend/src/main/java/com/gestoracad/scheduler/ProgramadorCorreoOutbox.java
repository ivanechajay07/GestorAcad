package com.gestoracad.scheduler;

import com.gestoracad.service.ServicioCorreoOutbox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Dispara el procesamiento periódico de la cola de correos. Se mantiene como
 * componente separado para que el servicio de outbox sea fácil de probar sin
 * depender del planificador.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Component
public class ProgramadorCorreoOutbox {

    private static final Logger log = LoggerFactory.getLogger(ProgramadorCorreoOutbox.class);

    private final ServicioCorreoOutbox correoOutboxService;

    public ProgramadorCorreoOutbox(ServicioCorreoOutbox correoOutboxService) {
        this.correoOutboxService = correoOutboxService;
    }

    @Scheduled(
            fixedDelayString = "${application.notifications.email.outbox.interval-ms:30000}",
            initialDelayString = "${application.notifications.email.outbox.initial-delay-ms:15000}")
    public void procesar() {
        try {
            correoOutboxService.procesarPendientes();
        } catch (RuntimeException ex) {
            // El planificador no debe detenerse por un fallo puntual.
            log.warn("Fallo al procesar el outbox de correo: {}", ex.getMessage());
        }
    }
}
