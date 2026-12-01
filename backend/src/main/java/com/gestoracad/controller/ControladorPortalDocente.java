package com.gestoracad.controller;

import com.gestoracad.dto.DtoActa;
import com.gestoracad.dto.DtoArchivoDescarga;
import com.gestoracad.dto.DtoAsistencia;
import com.gestoracad.dto.DtoCalificacion;
import com.gestoracad.dto.DtoCalificacionEntrega;
import com.gestoracad.dto.DtoComunicado;
import com.gestoracad.dto.DtoComunicadoRequest;
import com.gestoracad.dto.DtoEntregaTarea;
import com.gestoracad.dto.DtoEvaluacion;
import com.gestoracad.dto.DtoGuardarLibroNotas;
import com.gestoracad.dto.DtoJustificacionAsistencia;
import com.gestoracad.dto.DtoLibroNotas;
import com.gestoracad.dto.DtoLibroNotasActualizado;
import com.gestoracad.dto.DtoMaterial;
import com.gestoracad.dto.DtoMaterialRequest;
import com.gestoracad.dto.DtoRegistroAuditoria;
import com.gestoracad.dto.DtoReporteExportacion;
import com.gestoracad.dto.DtoResolucionJustificacion;
import com.gestoracad.dto.DtoRespuestaApi;
import com.gestoracad.dto.DtoSeccionDocente;
import com.gestoracad.dto.DtoTarea;
import com.gestoracad.dto.DtoTareaRequest;
import com.gestoracad.service.ServicioPortalDocente;
import com.gestoracad.service.ServicioReportesPdf;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Operaciones del docente limitadas a sus propias secciones.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@RestController
@RequestMapping("/api/v1/portal/teacher")
@PreAuthorize("hasRole('DOCENTE')")
@Tag(name = "Portal docente", description = "Notas, asistencia y actas de las secciones propias")
public class ControladorPortalDocente {

    private final ServicioPortalDocente portalService;
    private final ServicioReportesPdf reportPdfService;

    public ControladorPortalDocente(ServicioPortalDocente portalService,
                                    ServicioReportesPdf reportPdfService) {
        this.portalService = portalService;
        this.reportPdfService = reportPdfService;
    }

    @GetMapping("/sections/{id}")
    @Operation(summary = "Detalle de una sección propia")
    public ResponseEntity<DtoRespuestaApi<DtoSeccionDocente>> getSection(@PathVariable Long id) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(portalService.getSection(id), "Sección obtenida"));
    }

    @GetMapping("/sections/{id}/history")
    @Operation(summary = "Historial de cambios de notas y actas de una sección")
    public ResponseEntity<DtoRespuestaApi<List<DtoRegistroAuditoria>>> getSectionHistory(@PathVariable Long id) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.getSectionHistory(id), "Historial obtenido"));
    }

    @GetMapping("/sections/{id}/acta.pdf")
    @PreAuthorize("hasRole('DOCENTE')")
    @Operation(summary = "Acta de una sección propia en PDF",
            description = "Genera el PDF del acta sin exigir el permiso ACTA_VIEW; valida la propiedad de la sección")
    public ResponseEntity<byte[]> getActaPdf(@PathVariable Long id, HttpServletRequest request) {
        String clientIp = request.getHeader("X-Forwarded-For");
        if (clientIp != null && !clientIp.isBlank()) {
            clientIp = clientIp.split(",")[0].trim();
        } else {
            clientIp = request.getRemoteAddr();
        }
        DtoReporteExportacion report = reportPdfService.exportarActaDocente(
                id, clientIp, request.getHeader("User-Agent"));
        return pdfResponse(report);
    }

    @GetMapping("/sections/{id}/evaluations")
    @Operation(summary = "Evaluaciones de una sección propia")
    public ResponseEntity<DtoRespuestaApi<List<DtoEvaluacion>>> getEvaluations(@PathVariable Long id) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(portalService.getEvaluations(id), "Evaluaciones obtenidas"));
    }

    @PostMapping("/sections/{id}/evaluations")
    @Operation(summary = "Crear una evaluación en una sección propia")
    public ResponseEntity<DtoRespuestaApi<DtoEvaluacion>> createEvaluation(
            @PathVariable Long id,
            @Valid @RequestBody DtoEvaluacion dto,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.createEvaluation(id, dto, request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Evaluación creada correctamente"));
    }

    @PutMapping("/evaluations/{id}")
    @Operation(summary = "Actualizar una evaluación propia")
    public ResponseEntity<DtoRespuestaApi<DtoEvaluacion>> updateEvaluation(
            @PathVariable Long id,
            @Valid @RequestBody DtoEvaluacion dto,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.updateEvaluation(id, dto, request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Evaluación actualizada correctamente"));
    }

    @PutMapping("/evaluations/{id}/publish")
    @Operation(summary = "Publicar u ocultar las notas de una evaluación")
    public ResponseEntity<DtoRespuestaApi<Void>> publishEvaluation(
            @PathVariable Long id,
            @RequestParam boolean published,
            HttpServletRequest request) {
        portalService.publishEvaluation(id, published,
                request.getRemoteAddr(), request.getHeader("User-Agent"));
        return ResponseEntity.ok(DtoRespuestaApi.ok(null,
                published ? "Notas publicadas correctamente" : "Notas ocultas correctamente"));
    }

    @GetMapping("/evaluations/{id}/grades")
    @Operation(summary = "Notas de una evaluación propia")
    public ResponseEntity<DtoRespuestaApi<List<DtoCalificacion>>> getGrades(@PathVariable Long id) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(portalService.getGrades(id), "Notas obtenidas"));
    }

    @PutMapping("/evaluations/{id}/grades")
    @Operation(summary = "Guardar notas de una evaluación propia")
    public ResponseEntity<DtoRespuestaApi<Void>> saveGrades(
            @PathVariable Long id, @RequestBody List<DtoCalificacion> grades, HttpServletRequest request) {
        portalService.saveGrades(id, grades, request.getRemoteAddr(), request.getHeader("User-Agent"));
        return ResponseEntity.ok(DtoRespuestaApi.ok(null, "Notas guardadas correctamente"));
    }

    @GetMapping("/sections/{id}/gradebook")
    @Operation(summary = "Libro de notas consolidado de una sección propia")
    public ResponseEntity<DtoRespuestaApi<DtoLibroNotas>> getGradebook(@PathVariable Long id) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(portalService.getGradebook(id), "Libro de notas obtenido"));
    }

    @GetMapping("/sections/{id}/gradebook.xlsx")
    @Operation(summary = "Exportar el libro de notas consolidado en Excel")
    public ResponseEntity<byte[]> exportGradebookXlsx(@PathVariable Long id, HttpServletRequest request) {
        DtoArchivoDescarga file = portalService.exportGradebookXlsx(
                id, request.getRemoteAddr(), request.getHeader("User-Agent"));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + file.filename() + "\"")
                .contentType(MediaType.parseMediaType(file.contentType()))
                .body(file.content());
    }

    @PutMapping("/sections/{id}/gradebook")
    @Operation(summary = "Guardar el libro de notas consolidado en lote")
    public ResponseEntity<DtoRespuestaApi<DtoLibroNotasActualizado>> saveGradebook(
            @PathVariable Long id,
            @Valid @RequestBody DtoGuardarLibroNotas dto,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.saveGradebook(id, dto, request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Libro de notas guardado correctamente"));
    }

    @GetMapping("/sections/{id}/attendance")
    @Operation(summary = "Asistencia de una sección propia")
    public ResponseEntity<DtoRespuestaApi<List<DtoAsistencia>>> getAttendance(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(portalService.getAttendance(id, date), "Asistencia obtenida"));
    }

    @GetMapping("/sections/{id}/attendance/history")
    @Operation(summary = "Historial acumulado de asistencia de una sección propia")
    public ResponseEntity<DtoRespuestaApi<List<DtoAsistencia>>> getAttendanceHistory(@PathVariable Long id) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.getAttendanceHistory(id), "Historial de asistencia obtenido"));
    }

    @GetMapping("/sections/{id}/justifications")
    @Operation(summary = "Justificaciones de asistencia de una sección propia")
    public ResponseEntity<DtoRespuestaApi<List<DtoJustificacionAsistencia>>> getJustifications(
            @PathVariable Long id) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.getJustifications(id), "Justificaciones obtenidas"));
    }

    @PutMapping("/justifications/{id}")
    @Operation(summary = "Aprobar o rechazar una justificación de asistencia")
    public ResponseEntity<DtoRespuestaApi<DtoJustificacionAsistencia>> resolveJustification(
            @PathVariable Long id,
            @Valid @RequestBody DtoResolucionJustificacion dto,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.resolveJustification(id, dto,
                        request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Justificación resuelta correctamente"));
    }

    @GetMapping("/sections/{id}/announcements")
    @Operation(summary = "Comunicados de una sección propia")
    public ResponseEntity<DtoRespuestaApi<List<DtoComunicado>>> getAnnouncements(@PathVariable Long id) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.getAnnouncements(id), "Comunicados obtenidos"));
    }

    @PostMapping("/sections/{id}/announcements")
    @Operation(summary = "Publicar un comunicado en una sección propia")
    public ResponseEntity<DtoRespuestaApi<DtoComunicado>> createAnnouncement(
            @PathVariable Long id,
            @Valid @RequestBody DtoComunicadoRequest dto,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.createAnnouncement(id, dto,
                        request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Comunicado publicado correctamente"));
    }

    @PutMapping("/announcements/{id}")
    @Operation(summary = "Actualizar un comunicado propio")
    public ResponseEntity<DtoRespuestaApi<DtoComunicado>> updateAnnouncement(
            @PathVariable Long id,
            @Valid @RequestBody DtoComunicadoRequest dto,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.updateAnnouncement(id, dto,
                        request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Comunicado actualizado correctamente"));
    }

    @DeleteMapping("/announcements/{id}")
    @Operation(summary = "Retirar un comunicado propio")
    public ResponseEntity<DtoRespuestaApi<Void>> deleteAnnouncement(
            @PathVariable Long id,
            HttpServletRequest request) {
        portalService.deleteAnnouncement(id,
                request.getRemoteAddr(), request.getHeader("User-Agent"));
        return ResponseEntity.ok(DtoRespuestaApi.ok(null, "Comunicado retirado correctamente"));
    }

    @GetMapping("/sections/{id}/materials")
    @Operation(summary = "Materiales de una sección propia")
    public ResponseEntity<DtoRespuestaApi<List<DtoMaterial>>> getMaterials(@PathVariable Long id) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.getMaterials(id), "Materiales obtenidos"));
    }

    @PostMapping(value = "/sections/{id}/materials", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Publicar un material en una sección propia")
    public ResponseEntity<DtoRespuestaApi<DtoMaterial>> createMaterial(
            @PathVariable Long id,
            @Valid @RequestPart("data") DtoMaterialRequest dto,
            @RequestPart(value = "file", required = false) MultipartFile file,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.createMaterial(id, dto, file,
                        request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Material publicado correctamente"));
    }

    @PutMapping("/materials/{id}")
    @Operation(summary = "Actualizar un material propio")
    public ResponseEntity<DtoRespuestaApi<DtoMaterial>> updateMaterial(
            @PathVariable Long id,
            @Valid @RequestBody DtoMaterialRequest dto,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.updateMaterial(id, dto,
                        request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Material actualizado correctamente"));
    }

    @DeleteMapping("/materials/{id}")
    @Operation(summary = "Retirar un material propio")
    public ResponseEntity<DtoRespuestaApi<Void>> deleteMaterial(
            @PathVariable Long id,
            HttpServletRequest request) {
        portalService.deleteMaterial(id,
                request.getRemoteAddr(), request.getHeader("User-Agent"));
        return ResponseEntity.ok(DtoRespuestaApi.ok(null, "Material retirado correctamente"));
    }

    @GetMapping("/sections/{id}/tasks")
    @Operation(summary = "Tareas de una sección propia")
    public ResponseEntity<DtoRespuestaApi<List<DtoTarea>>> getTasks(@PathVariable Long id) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.getTasks(id), "Tareas obtenidas"));
    }

    @PostMapping("/sections/{id}/tasks")
    @Operation(summary = "Publicar una tarea en una sección propia")
    public ResponseEntity<DtoRespuestaApi<DtoTarea>> createTask(
            @PathVariable Long id,
            @Valid @RequestBody DtoTareaRequest dto,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.createTask(id, dto,
                        request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Tarea publicada correctamente"));
    }

    @PutMapping("/tasks/{id}")
    @Operation(summary = "Actualizar una tarea propia")
    public ResponseEntity<DtoRespuestaApi<DtoTarea>> updateTask(
            @PathVariable Long id,
            @Valid @RequestBody DtoTareaRequest dto,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.updateTask(id, dto,
                        request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Tarea actualizada correctamente"));
    }

    @DeleteMapping("/tasks/{id}")
    @Operation(summary = "Retirar una tarea propia")
    public ResponseEntity<DtoRespuestaApi<Void>> deleteTask(
            @PathVariable Long id,
            HttpServletRequest request) {
        portalService.deleteTask(id,
                request.getRemoteAddr(), request.getHeader("User-Agent"));
        return ResponseEntity.ok(DtoRespuestaApi.ok(null, "Tarea retirada correctamente"));
    }

    @GetMapping("/tasks/{id}/submissions")
    @Operation(summary = "Entregas de una tarea propia")
    public ResponseEntity<DtoRespuestaApi<List<DtoEntregaTarea>>> getTaskSubmissions(
            @PathVariable Long id) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.getTaskSubmissions(id), "Entregas obtenidas"));
    }

    @PutMapping("/submissions/{id}")
    @Operation(summary = "Calificar una entrega")
    public ResponseEntity<DtoRespuestaApi<DtoEntregaTarea>> gradeSubmission(
            @PathVariable Long id,
            @Valid @RequestBody DtoCalificacionEntrega dto,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.gradeSubmission(id, dto,
                        request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Entrega calificada correctamente"));
    }

    @PutMapping("/sections/{id}/attendance")
    @Operation(summary = "Guardar asistencia de una sección propia")
    public ResponseEntity<DtoRespuestaApi<Void>> saveAttendance(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestBody List<DtoAsistencia> attendance, HttpServletRequest request) {
        portalService.saveAttendance(id, date, attendance,
                request.getRemoteAddr(), request.getHeader("User-Agent"));
        return ResponseEntity.ok(DtoRespuestaApi.ok(null, "Asistencia guardada correctamente"));
    }

    @GetMapping("/sections/{id}/act")
    @Operation(summary = "Acta de una sección propia")
    public ResponseEntity<DtoRespuestaApi<DtoActa>> getActa(@PathVariable Long id) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(portalService.getActa(id), "Acta obtenida"));
    }

    @DeleteMapping("/evaluations/{id}")
    @Operation(summary = "Eliminar una evaluación propia")
    public ResponseEntity<DtoRespuestaApi<Void>> deleteEvaluation(
            @PathVariable Long id,
            HttpServletRequest request) {
        portalService.deleteEvaluation(id,
                request.getRemoteAddr(), request.getHeader("User-Agent"));
        return ResponseEntity.ok(DtoRespuestaApi.ok(null, "Evaluación eliminada correctamente"));
    }

    private ResponseEntity<byte[]> pdfResponse(DtoReporteExportacion report) {
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(report.nombreArchivo(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(report.contenido());
    }
}
