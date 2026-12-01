package com.gestoracad.service.impl;

import com.gestoracad.dto.DtoMensajeDirecto;
import com.gestoracad.dto.DtoLecturaMensaje;
import com.gestoracad.entity.Usuario;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestoracad.exception.ExcepcionRecursoNoEncontrado;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.security.UtilidadesSeguridad;
import com.gestoracad.service.ServicioEventosMensajeria;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Registro en memoria de conexiones SSE por usuario. Cada navegador puede
 * mantener más de una pestaña abierta, por eso se guardan varias conexiones
 * por usuario.
 */
@Service
public class ServicioEventosMensajeriaImpl implements ServicioEventosMensajeria {

    private static final Logger log = LoggerFactory.getLogger(ServicioEventosMensajeriaImpl.class);

    private final Map<Long, List<SseEmitter>> connections = new ConcurrentHashMap<>();
    private final RepositorioUsuario userRepository;
    private final ObjectMapper objectMapper;

    public ServicioEventosMensajeriaImpl(RepositorioUsuario userRepository, ObjectMapper objectMapper) {
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    public SseEmitter subscribe() {
        Usuario user = currentUser();
        SseEmitter emitter = new SseEmitter(0L);
        List<SseEmitter> userConnections = connections.computeIfAbsent(
                user.getId(), id -> new CopyOnWriteArrayList<>());
        userConnections.add(emitter);

        emitter.onCompletion(() -> remove(user.getId(), emitter));
        emitter.onTimeout(() -> remove(user.getId(), emitter));
        emitter.onError(error -> remove(user.getId(), emitter));

        try {
            emitter.send(SseEmitter.event().name("connected").data("ok"));
        } catch (IOException ex) {
            remove(user.getId(), emitter);
        }
        return emitter;
    }

    @Override
    public void publishToUser(Long userId, DtoMensajeDirecto message) {
        publishAfterCommit(userId, "message", message);
    }

    @Override
    public void publishRead(Long userId, DtoLecturaMensaje receipt) {
        publishAfterCommit(userId, "read", receipt);
    }

    private void publishAfterCommit(Long userId, String event, Object payload) {
        if (userId == null) return;
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sendToUser(userId, event, payload);
                }
            });
            return;
        }
        sendToUser(userId, event, payload);
    }

    private void sendToUser(Long userId, String event, Object payload) {
        List<SseEmitter> userConnections = connections.get(userId);
        log.debug("SSE publish event={} userId={} connections={}", event, userId,
                userConnections == null ? 0 : userConnections.size());
        if (userConnections == null || userConnections.isEmpty()) return;
        String json;
        try {
            json = objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException ex) {
            log.warn("No se pudo serializar el evento SSE {}", event, ex);
            return;
        }
        for (SseEmitter emitter : userConnections) {
            try {
                emitter.send(SseEmitter.event().name(event).data(json));
            } catch (IOException | IllegalStateException ex) {
                log.warn("SSE send failed event={} userId={}: {}", event, userId, ex.toString());
                remove(userId, emitter);
                emitter.completeWithError(ex);
            }
        }
    }

    private void remove(Long userId, SseEmitter emitter) {
        List<SseEmitter> userConnections = connections.get(userId);
        if (userConnections == null) return;
        userConnections.remove(emitter);
        if (userConnections.isEmpty()) {
            connections.remove(userId, userConnections);
        }
    }

    private Usuario currentUser() {
        String username = UtilidadesSeguridad.getCurrentUsername();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Usuario", "username", username));
    }
}
