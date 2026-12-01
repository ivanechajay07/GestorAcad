package com.gestoracad.service.impl;

import com.gestoracad.entity.CorreoOutbox;
import com.gestoracad.entity.EstadoCorreoOutbox;
import com.gestoracad.repository.RepositorioCorreoOutbox;
import com.gestoracad.service.ServicioCorreo;
import com.gestoracad.service.ServicioCorreoOutbox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Implementación de la cola de correos con reintentos acotados.
 * <p>
 * Reglas de reintento:
 * <ul>
 *   <li>Máximo 5 intentos por correo.</li>
 *   <li>Cada fallo incrementa {@code intentos}, marca {@code FALLIDO} y
 *       programa el siguiente intento con una espera creciente (30 s por
 *       intento, tope de 5 min).</li>
 *   <li>Si el envío está deshabilitado ({@code MAIL_ENABLED=false}) no se
 *       consumen intentos: los correos permanecen {@code PENDIENTE}.</li>
 * </ul>
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Service
public class ServicioCorreoOutboxImpl implements ServicioCorreoOutbox {

    private static final Logger log = LoggerFactory.getLogger(ServicioCorreoOutboxImpl.class);

    static final int MAX_INTENTOS = 5;
    private static final List<EstadoCorreoOutbox> ESTADOS_REINTENTABLES =
            List.of(EstadoCorreoOutbox.PENDIENTE, EstadoCorreoOutbox.FALLIDO);

    private final RepositorioCorreoOutbox outboxRepository;
    private final ServicioCorreo emailService;

    public ServicioCorreoOutboxImpl(RepositorioCorreoOutbox outboxRepository,
                                    ServicioCorreo emailService) {
        this.outboxRepository = outboxRepository;
        this.emailService = emailService;
    }

    @Override
    // Transacción independiente: un fallo del outbox no debe marcar como
    // rollback-only la notificación persistente que lo originó.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean encolar(String destinatario, String asunto, String mensaje, String enlace) {
        if (destinatario == null || destinatario.isBlank()) {
            log.debug("Correo no encolado: destinatario vacío");
            return false;
        }

        CorreoOutbox correo = new CorreoOutbox();
        correo.setDestinatario(truncate(destinatario.trim(), 150));
        correo.setAsunto(truncate(safe(asunto), 200));
        correo.setCuerpo(truncate(safe(mensaje), 2000));
        correo.setEnlace(truncate(enlace, 255));
        correo.setEstado(EstadoCorreoOutbox.PENDIENTE);
        correo.setIntentos(0);
        correo.setProgramadoAt(LocalDateTime.now());
        correo.setActive(true);
        outboxRepository.save(correo);
        return true;
    }

    @Override
    public int procesarPendientes() {
        if (!emailService.estaHabilitado()) {
            // No se consumen intentos mientras el correo está deshabilitado.
            log.debug("Outbox de correo omitido: el envío por correo está deshabilitado");
            return 0;
        }

        List<CorreoOutbox> pendientes = outboxRepository
                .findTop50ByEstadoInAndIntentosLessThanAndProgramadoAtLessThanEqualAndActiveTrueOrderByProgramadoAtAsc(
                        ESTADOS_REINTENTABLES, MAX_INTENTOS, LocalDateTime.now());

        int enviados = 0;
        for (CorreoOutbox correo : pendientes) {
            if (procesarCorreo(correo)) {
                enviados++;
            }
            outboxRepository.save(correo);
        }
        if (!pendientes.isEmpty()) {
            log.debug("Outbox de correo: {} de {} enviados", enviados, pendientes.size());
        }
        return enviados;
    }

    private boolean procesarCorreo(CorreoOutbox correo) {
        String error = null;
        boolean enviado = false;
        try {
            enviado = emailService.enviar(
                    correo.getDestinatario(), correo.getAsunto(), correo.getCuerpo(), correo.getEnlace());
        } catch (RuntimeException ex) {
            error = ex.getMessage();
            log.warn("Excepción al enviar correo del outbox id={}: {}", correo.getId(), error);
        }

        LocalDateTime ahora = LocalDateTime.now();
        if (enviado) {
            correo.setEstado(EstadoCorreoOutbox.ENVIADO);
            correo.setEnviadoAt(ahora);
            correo.setUltimoError(null);
            return true;
        }

        int intentos = correo.getIntentos() + 1;
        correo.setIntentos(intentos);
        correo.setEstado(EstadoCorreoOutbox.FALLIDO);
        correo.setUltimoError(truncate(mensajeError(error, intentos), 500));
        // Espera creciente para no saturar SMTP; el lote se reintenta en la
        // siguiente pasada del programador cuando se cumpla programadoAt.
        correo.setProgramadoAt(ahora.plusSeconds(Math.min(300L, 30L * intentos)));
        return false;
    }

    private String mensajeError(String error, int intentos) {
        String base = (error == null || error.isBlank())
                ? "No se pudo enviar el correo"
                : "No se pudo enviar el correo: " + error;
        if (intentos >= MAX_INTENTOS) {
            return base + " (máximo de intentos alcanzado)";
        }
        return base + " (intento " + intentos + " de " + MAX_INTENTOS + ")";
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    private String truncate(String value, int max) {
        if (value == null) return null;
        return value.length() <= max ? value : value.substring(0, max);
    }
}
