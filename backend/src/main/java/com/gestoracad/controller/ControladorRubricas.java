package com.gestoracad.controller;

import com.gestoracad.dto.DtoRespuestaApi;
import com.gestoracad.dto.DtoRubricaEvaluacion;
import com.gestoracad.dto.DtoRubricaNota;
import com.gestoracad.dto.DtoRubricaNotaRequest;
import com.gestoracad.dto.DtoRubricaRequest;
import com.gestoracad.service.ServicioRubricas;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Rúbricas de evaluación y notas por competencias.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@RestController
@RequestMapping("/api/v1/portal")
@Tag(name = "Rúbricas por evaluación", description = "Criterios, puntajes y resumen por competencias")
public class ControladorRubricas {

    private final ServicioRubricas rubricService;

    public ControladorRubricas(ServicioRubricas rubricService) {
        this.rubricService = rubricService;
    }

    @GetMapping("/teacher/evaluations/{id}/rubric")
    @PreAuthorize("hasRole('DOCENTE')")
    @Operation(summary = "Obtener la rúbrica configurada de una evaluación propia")
    public ResponseEntity<DtoRespuestaApi<DtoRubricaEvaluacion>> getTeacherRubric(@PathVariable Long id) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                rubricService.getTeacherRubric(id), "Rúbrica obtenida"));
    }

    @PutMapping("/teacher/evaluations/{id}/rubric")
    @PreAuthorize("hasRole('DOCENTE')")
    @Operation(summary = "Crear o reemplazar los criterios de la rúbrica de una evaluación propia",
            description = "Los pesos de los criterios deben sumar exactamente 100")
    public ResponseEntity<DtoRespuestaApi<DtoRubricaEvaluacion>> saveTeacherRubric(
            @PathVariable Long id,
            @Valid @RequestBody DtoRubricaRequest dto,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                rubricService.saveTeacherRubric(id, dto,
                        request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Rúbrica guardada correctamente"));
    }

    @GetMapping("/teacher/evaluations/{id}/students/{studentId}/rubric")
    @PreAuthorize("hasRole('DOCENTE')")
    @Operation(summary = "Obtener los puntajes de rúbrica de un estudiante")
    public ResponseEntity<DtoRespuestaApi<DtoRubricaNota>> getStudentRubric(
            @PathVariable Long id,
            @PathVariable Long studentId) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                rubricService.getStudentRubric(id, studentId), "Rúbrica del estudiante obtenida"));
    }

    @PutMapping("/teacher/evaluations/{id}/students/{studentId}/rubric")
    @PreAuthorize("hasRole('DOCENTE')")
    @Operation(summary = "Puntuar la rúbrica de un estudiante y recalcular su nota",
            description = "Todos los criterios deben puntuarse en escala 0-20; la nota final es ponderada")
    public ResponseEntity<DtoRespuestaApi<DtoRubricaNota>> saveStudentRubric(
            @PathVariable Long id,
            @PathVariable Long studentId,
            @Valid @RequestBody DtoRubricaNotaRequest dto,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                rubricService.saveStudentRubric(id, studentId, dto,
                        request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Rúbrica puntuada y nota actualizada"));
    }

    @GetMapping("/student/evaluations/{id}/rubric")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Consultar la rúbrica propia de una evaluación",
            description = "Vista de solo lectura con criterios, puntajes y resumen por competencia")
    public ResponseEntity<DtoRespuestaApi<DtoRubricaNota>> getMyRubric(@PathVariable Long id) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                rubricService.getMyRubric(id), "Rúbrica obtenida"));
    }
}
