package com.gestoracad.controller;

import com.gestoracad.dto.DtoActualizarPreferenciaNotificacion;
import com.gestoracad.dto.DtoPreferenciaNotificacion;
import com.gestoracad.dto.DtoRespuestaApi;
import com.gestoracad.service.ServicioPreferenciaNotificacion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Preferencias de notificación del usuario autenticado (cualquier rol).
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@RestController
@RequestMapping("/api/v1/notifications/preferences")
@PreAuthorize("isAuthenticated()")
@Tag(name = "Notificaciones", description = "Preferencias de correo y push del usuario")
public class ControladorPreferenciasNotificacion {

    private final ServicioPreferenciaNotificacion preferenceService;

    public ControladorPreferenciasNotificacion(
            ServicioPreferenciaNotificacion preferenceService) {
        this.preferenceService = preferenceService;
    }

    @GetMapping
    @Operation(summary = "Obtener preferencias de notificación del usuario autenticado")
    public ResponseEntity<DtoRespuestaApi<DtoPreferenciaNotificacion>> obtener() {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                preferenceService.obtener(), "Preferencias de notificación obtenidas"));
    }

    @PutMapping
    @Operation(summary = "Actualizar preferencias de notificación del usuario autenticado")
    public ResponseEntity<DtoRespuestaApi<DtoPreferenciaNotificacion>> actualizar(
            @Valid @RequestBody DtoActualizarPreferenciaNotificacion request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                preferenceService.actualizar(
                        Boolean.TRUE.equals(request.getEmailEnabled()),
                        Boolean.TRUE.equals(request.getPushEnabled())),
                "Preferencias de notificación actualizadas"));
    }
}
