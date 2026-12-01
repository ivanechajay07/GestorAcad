package com.gestoracad.controller;

import com.gestoracad.dto.DtoEvaluacionDocente;
import com.gestoracad.dto.DtoEvaluacionDocenteRequest;
import com.gestoracad.dto.DtoRespuestaApi;
import com.gestoracad.service.ServicioEvaluacionDocente;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Evaluación del desempeño docente.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@RestController
@RequestMapping("/api/v1/portal")
@Tag(name = "Evaluación docente", description = "Opiniones de los estudiantes sobre sus docentes")
public class ControladorEvaluacionDocente {

    private final ServicioEvaluacionDocente evaluationService;

    public ControladorEvaluacionDocente(ServicioEvaluacionDocente evaluationService) {
        this.evaluationService = evaluationService;
    }

    @GetMapping("/student/teacher-evaluations")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Evaluaciones docentes registradas por el estudiante")
    public ResponseEntity<DtoRespuestaApi<List<DtoEvaluacionDocente>>> studentEvaluations() {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                evaluationService.getMyEvaluations(), "Evaluaciones obtenidas"));
    }

    @PostMapping("/student/sections/{id}/teacher-evaluation")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Registrar o actualizar la evaluación de un docente")
    public ResponseEntity<DtoRespuestaApi<DtoEvaluacionDocente>> saveEvaluation(
            @PathVariable Long id,
            @Valid @RequestBody DtoEvaluacionDocenteRequest dto,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                evaluationService.saveEvaluation(id, dto,
                        request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Evaluación registrada correctamente"));
    }

    @GetMapping("/teacher/sections/{id}/teacher-evaluations")
    @PreAuthorize("hasRole('DOCENTE')")
    @Operation(summary = "Evaluaciones recibidas en una sección propia")
    public ResponseEntity<DtoRespuestaApi<List<DtoEvaluacionDocente>>> sectionEvaluations(
            @PathVariable Long id) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                evaluationService.getSectionEvaluations(id), "Evaluaciones de la sección"));
    }
}
