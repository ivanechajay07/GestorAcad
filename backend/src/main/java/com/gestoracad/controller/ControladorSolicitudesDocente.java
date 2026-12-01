package com.gestoracad.controller;

import com.gestoracad.dto.DtoCambioNotaRequest;
import com.gestoracad.dto.DtoRectificacionActaRequest;
import com.gestoracad.dto.DtoResolucionRevisionNota;
import com.gestoracad.dto.DtoResolucionSolicitudDocente;
import com.gestoracad.dto.DtoRespuestaApi;
import com.gestoracad.dto.DtoRevisionNotaRequest;
import com.gestoracad.dto.DtoSolicitudDocente;
import com.gestoracad.service.ServicioSolicitudesDocente;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Solicitudes docentes", description = "Cambios de nota, revisiones, cierre y rectificación de actas")
public class ControladorSolicitudesDocente {

    private final ServicioSolicitudesDocente requestService;

    public ControladorSolicitudesDocente(ServicioSolicitudesDocente requestService) {
        this.requestService = requestService;
    }

    @PostMapping("/portal/teacher/evaluations/{evaluationId}/students/{studentId}/change-requests")
    @PreAuthorize("hasRole('DOCENTE')")
    @Operation(summary = "Solicitar cambio de nota")
    public ResponseEntity<DtoRespuestaApi<DtoSolicitudDocente>> createGradeChange(
            @PathVariable Long evaluationId,
            @PathVariable Long studentId,
            @Valid @RequestBody DtoCambioNotaRequest dto,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                requestService.createGradeChange(evaluationId, studentId, dto,
                        request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Solicitud registrada"));
    }

    @PostMapping("/portal/teacher/sections/{id}/act-rectification-requests")
    @PreAuthorize("hasRole('DOCENTE')")
    @Operation(summary = "Solicitar rectificación de acta")
    public ResponseEntity<DtoRespuestaApi<DtoSolicitudDocente>> createActaRequest(
            @PathVariable Long id,
            @Valid @RequestBody DtoRectificacionActaRequest dto,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                requestService.createActaRectification(id, dto,
                        request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Solicitud registrada"));
    }

    @GetMapping("/portal/teacher/sections/{id}/docente-requests")
    @PreAuthorize("hasRole('DOCENTE')")
    @Operation(summary = "Solicitudes de una sección")
    public ResponseEntity<DtoRespuestaApi<List<DtoSolicitudDocente>>> sectionRequests(@PathVariable Long id) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                requestService.getSectionRequests(id), "Solicitudes obtenidas"));
    }

    @PostMapping("/portal/teacher/sections/{id}/act-closure-requests")
    @PreAuthorize("hasRole('DOCENTE')")
    @Operation(summary = "Solicitar el cierre formal del acta")
    public ResponseEntity<DtoRespuestaApi<DtoSolicitudDocente>> createActaClosureRequest(
            @PathVariable Long id,
            @Valid @RequestBody DtoRectificacionActaRequest dto,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                requestService.createActaClosureRequest(id, dto,
                        request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Solicitud de cierre registrada"));
    }

    @GetMapping("/portal/teacher/sections/{id}/grade-reviews")
    @PreAuthorize("hasRole('DOCENTE')")
    @Operation(summary = "Revisiones de nota solicitadas por los estudiantes")
    public ResponseEntity<DtoRespuestaApi<List<DtoSolicitudDocente>>> sectionGradeReviews(@PathVariable Long id) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                requestService.getSectionGradeReviews(id), "Revisiones obtenidas"));
    }

    @PutMapping("/portal/teacher/grade-reviews/{id}")
    @PreAuthorize("hasRole('DOCENTE')")
    @Operation(summary = "Aprobar o rechazar una revisión de nota")
    public ResponseEntity<DtoRespuestaApi<DtoSolicitudDocente>> resolveGradeReview(
            @PathVariable Long id,
            @Valid @RequestBody DtoResolucionRevisionNota dto,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                requestService.resolveGradeReview(id, dto,
                        request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Revisión resuelta"));
    }

    @PostMapping("/portal/student/evaluations/{id}/review-requests")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Solicitar la revisión de una nota")
    public ResponseEntity<DtoRespuestaApi<DtoSolicitudDocente>> createReviewRequest(
            @PathVariable Long id,
            @Valid @RequestBody DtoRevisionNotaRequest dto,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                requestService.createReviewRequest(id, dto,
                        request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Solicitud de revisión registrada"));
    }

    @GetMapping("/portal/student/review-requests")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Revisiones de nota solicitadas por el estudiante")
    public ResponseEntity<DtoRespuestaApi<List<DtoSolicitudDocente>>> studentReviewRequests() {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                requestService.getStudentReviewRequests(), "Revisiones obtenidas"));
    }

    @GetMapping("/coordinator/requests")
    @PreAuthorize("hasRole('UNIVERSIDAD')")
    @Operation(summary = "Solicitudes docentes pendientes y resueltas")
    public ResponseEntity<DtoRespuestaApi<List<DtoSolicitudDocente>>> listRequests() {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                requestService.listRequests(), "Solicitudes obtenidas"));
    }

    @PutMapping("/coordinator/requests/{id}")
    @PreAuthorize("hasRole('UNIVERSIDAD')")
    @Operation(summary = "Aprobar o rechazar una solicitud docente")
    public ResponseEntity<DtoRespuestaApi<DtoSolicitudDocente>> resolveRequest(
            @PathVariable Long id,
            @Valid @RequestBody DtoResolucionSolicitudDocente dto,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                requestService.resolveRequest(id, dto,
                        request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Solicitud resuelta"));
    }
}
