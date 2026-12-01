package com.gestoracad.controller;

import com.gestoracad.dto.DtoNotificacionPersistente;
import com.gestoracad.dto.DtoRespuestaApi;
import com.gestoracad.service.ServicioNotificacion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Notificaciones persistentes del estudiante.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@RestController
@RequestMapping("/api/v1/portal/student/notifications")
@PreAuthorize("hasRole('ESTUDIANTE')")
@Tag(name = "Notificaciones", description = "Bandeja persistente de novedades del estudiante")
public class ControladorNotificacionesPersistentes {

    private final ServicioNotificacion notificationService;

    public ControladorNotificacionesPersistentes(ServicioNotificacion notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    @Operation(summary = "Notificaciones del estudiante autenticado")
    public ResponseEntity<DtoRespuestaApi<List<DtoNotificacionPersistente>>> notifications() {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                notificationService.getMyNotifications(), "Notificaciones obtenidas"));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Cantidad de notificaciones sin leer")
    public ResponseEntity<DtoRespuestaApi<Long>> unreadCount() {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                notificationService.getMyUnreadCount(), "Notificaciones sin leer"));
    }

    @PutMapping("/{id}/read")
    @Operation(summary = "Marcar una notificación como leída")
    public ResponseEntity<DtoRespuestaApi<DtoNotificacionPersistente>> markRead(@PathVariable Long id) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                notificationService.markRead(id), "Notificación marcada como leída"));
    }

    @PutMapping("/read-all")
    @Operation(summary = "Marcar todas las notificaciones como leídas")
    public ResponseEntity<DtoRespuestaApi<Void>> markAllRead() {
        notificationService.markAllRead();
        return ResponseEntity.ok(DtoRespuestaApi.ok(null, "Notificaciones marcadas como leídas"));
    }
}
