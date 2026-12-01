package com.gestoracad.controller;

import com.gestoracad.dto.DtoResolucionSolicitud;
import com.gestoracad.dto.DtoRespuestaApi;
import com.gestoracad.dto.DtoSolicitudAcademica;
import com.gestoracad.dto.DtoSolicitudRequest;
import com.gestoracad.service.ServicioSolicitudesAcademicas;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Trámites académicos del estudiante y su resolución administrativa.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Solicitudes académicas", description = "Trámites y solicitudes de los estudiantes")
public class ControladorSolicitudesAcademicas {

    private final ServicioSolicitudesAcademicas requestService;

    public ControladorSolicitudesAcademicas(ServicioSolicitudesAcademicas requestService) {
        this.requestService = requestService;
    }

    @GetMapping("/portal/student/requests")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Solicitudes del estudiante autenticado")
    public ResponseEntity<DtoRespuestaApi<List<DtoSolicitudAcademica>>> studentRequests() {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                requestService.getStudentRequests(), "Solicitudes obtenidas"));
    }

    @PostMapping("/portal/student/requests")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Registrar una solicitud académica")
    public ResponseEntity<DtoRespuestaApi<DtoSolicitudAcademica>> createRequest(
            @Valid @RequestBody DtoSolicitudRequest dto,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                requestService.create(dto, request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Solicitud registrada correctamente"));
    }

    @PutMapping("/portal/student/requests/{id}/cancel")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Cancelar una solicitud pendiente")
    public ResponseEntity<DtoRespuestaApi<DtoSolicitudAcademica>> cancelRequest(
            @PathVariable Long id,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                requestService.cancel(id, request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Solicitud cancelada correctamente"));
    }

    @GetMapping("/requests")
    @PreAuthorize("hasRole('UNIVERSIDAD')")
    @Operation(summary = "Listado administrativo de solicitudes académicas")
    public ResponseEntity<DtoRespuestaApi<List<DtoSolicitudAcademica>>> allRequests(
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                requestService.getAll(status), "Solicitudes obtenidas"));
    }

    @PutMapping("/requests/{id}")
    @PreAuthorize("hasRole('UNIVERSIDAD')")
    @Operation(summary = "Aprobar o rechazar una solicitud académica")
    public ResponseEntity<DtoRespuestaApi<DtoSolicitudAcademica>> resolveRequest(
            @PathVariable Long id,
            @Valid @RequestBody DtoResolucionSolicitud dto,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                requestService.resolve(id, dto,
                        request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Solicitud resuelta correctamente"));
    }
}
