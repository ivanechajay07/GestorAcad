package com.gestoracad.controller;

import com.gestoracad.dto.DtoActaPreview;
import com.gestoracad.dto.DtoAsistenciaEstudiante;
import com.gestoracad.dto.DtoComunicado;
import com.gestoracad.dto.DtoEntregaRequest;
import com.gestoracad.dto.DtoEntregaTarea;
import com.gestoracad.dto.DtoEstadoCuenta;
import com.gestoracad.dto.DtoJustificacionAsistencia;
import com.gestoracad.dto.DtoPortalDocente;
import com.gestoracad.dto.DtoPortalEstudiante;
import com.gestoracad.dto.DtoReporteExportacion;
import com.gestoracad.dto.DtoRespuestaApi;
import com.gestoracad.dto.DtoSolicitudJustificacion;
import com.gestoracad.dto.DtoTrabajoCurso;
import com.gestoracad.service.ServicioPortalAcademico;
import com.gestoracad.service.ServicioReportesPdf;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Controlador de portales personales de estudiante y docente.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@RestController
@RequestMapping("/api/v1/portal")
@Tag(name = "Portales académicos", description = "Resumen acotado por identidad para estudiantes y docentes")
public class ControladorPortalAcademico {

    private final ServicioPortalAcademico portalService;
    private final ServicioReportesPdf reportPdfService;

    public ControladorPortalAcademico(ServicioPortalAcademico portalService,
                                      ServicioReportesPdf reportPdfService) {
        this.portalService = portalService;
        this.reportPdfService = reportPdfService;
    }

    @GetMapping("/student/summary")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Resumen del estudiante autenticado")
    public ResponseEntity<DtoRespuestaApi<DtoPortalEstudiante>> studentSummary() {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.getStudentSummary(), "Resumen del estudiante obtenido"));
    }

    @GetMapping("/student/history")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Historial académico del estudiante autenticado",
            description = "Devuelve todas las matrículas, incluidas las de periodos anteriores y retiros")
    public ResponseEntity<DtoRespuestaApi<List<DtoPortalEstudiante.Curso>>> studentHistory() {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.getStudentHistory(), "Historial académico obtenido"));
    }

    @GetMapping("/student/sections/{sectionId}/attendance")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Asistencia detallada del estudiante en una sección",
            description = "Devuelve los registros diarios de asistencia del estudiante autenticado")
    public ResponseEntity<DtoRespuestaApi<List<DtoAsistenciaEstudiante>>> studentAttendance(
            @PathVariable Long sectionId) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.getStudentAttendance(sectionId), "Asistencia obtenida"));
    }

    @PostMapping(value = "/student/attendance/{attendanceId}/justification",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Solicitar justificación de una inasistencia",
            description = "El estudiante justifica una ausencia o tardanza propia")
    public ResponseEntity<DtoRespuestaApi<DtoJustificacionAsistencia>> requestJustification(
            @PathVariable Long attendanceId,
            @Valid @RequestPart("data") DtoSolicitudJustificacion dto,
            @RequestPart(value = "file", required = false) MultipartFile file,
            HttpServletRequest request) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.requestAttendanceJustification(attendanceId, dto, file,
                        request.getRemoteAddr(), request.getHeader("User-Agent")),
                "Justificación enviada correctamente"));
    }

    @GetMapping("/student/announcements")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Comunicados de las secciones del estudiante",
            description = "Incluye el estado de lectura de cada comunicado")
    public ResponseEntity<DtoRespuestaApi<List<DtoComunicado>>> studentAnnouncements() {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.getStudentAnnouncements(), "Comunicados obtenidos"));
    }

    @PutMapping("/student/announcements/{id}/read")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Marcar un comunicado como leído")
    public ResponseEntity<DtoRespuestaApi<DtoComunicado>> markAnnouncementRead(@PathVariable Long id) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.markAnnouncementRead(id), "Comunicado marcado como leído"));
    }

    @GetMapping("/student/coursework")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Materiales y tareas de los cursos del estudiante",
            description = "Incluye el estado de entrega de cada tarea")
    public ResponseEntity<DtoRespuestaApi<DtoTrabajoCurso>> studentCoursework() {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.getStudentCoursework(), "Materiales y tareas obtenidos"));
    }

    @GetMapping("/student/payments")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Estado de cuenta del estudiante autenticado",
            description = "Obligaciones, pagos realizados y vencimientos")
    public ResponseEntity<DtoRespuestaApi<DtoEstadoCuenta>> studentAccount() {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.getStudentAccount(), "Estado de cuenta obtenido"));
    }

    @PostMapping(value = "/student/tasks/{id}/submission", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Registrar o actualizar la entrega de una tarea")
    public ResponseEntity<DtoRespuestaApi<DtoEntregaTarea>> submitTask(
            @PathVariable Long id,
            @Valid @RequestPart("data") DtoEntregaRequest dto,
            @RequestPart(value = "file", required = false) MultipartFile file) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.submitTask(id, dto, file), "Entrega registrada correctamente"));
    }

    @GetMapping("/teacher/summary")
    @PreAuthorize("hasRole('DOCENTE')")
    @Operation(summary = "Resumen del docente autenticado")
    public ResponseEntity<DtoRespuestaApi<DtoPortalDocente>> teacherSummary() {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.getTeacherSummary(), "Resumen del docente obtenido"));
    }

    @GetMapping("/teacher/sections/{sectionId}/acta/preview")
    @PreAuthorize("hasRole('DOCENTE')")
    @Operation(summary = "Vista previa del acta de una sección",
            description = "Calcula promedios preliminares sin cerrar el acta")
    public ResponseEntity<DtoRespuestaApi<DtoActaPreview>> teacherActaPreview(@PathVariable Long sectionId) {
        return ResponseEntity.ok(DtoRespuestaApi.ok(
                portalService.getTeacherActaPreview(sectionId), "Vista previa del acta obtenida"));
    }

    @GetMapping("/student/sections/{sectionId}/constancia.pdf")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Constancia de notas del estudiante autenticado",
            description = "Genera un PDF con las notas y la asistencia del estudiante en una sección matriculada")
    public ResponseEntity<byte[]> studentConstancia(@PathVariable Long sectionId,
                                                    HttpServletRequest request) {
        DtoReporteExportacion report = reportPdfService.exportarConstanciaEstudiante(
                sectionId, clientIp(request), request.getHeader("User-Agent"));
        return pdfResponse(report);
    }

    @GetMapping("/student/report.pdf")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Reporte de avance académico del estudiante autenticado",
            description = "Genera un PDF con el resumen, la malla curricular y la matrícula vigente")
    public ResponseEntity<byte[]> studentReport(HttpServletRequest request) {
        DtoReporteExportacion report = reportPdfService.exportarReporteAvance(
                clientIp(request), request.getHeader("User-Agent"));
        return pdfResponse(report);
    }

    @GetMapping("/student/enrollment.pdf")
    @PreAuthorize("hasRole('ESTUDIANTE')")
    @Operation(summary = "Constancia de matrícula del estudiante autenticado",
            description = "Genera un PDF con la matrícula vigente, cursos y datos académicos")
    public ResponseEntity<byte[]> studentEnrollmentCertificate(HttpServletRequest request) {
        DtoReporteExportacion report = reportPdfService.exportarConstanciaMatricula(
                clientIp(request), request.getHeader("User-Agent"));
        return pdfResponse(report);
    }

    @GetMapping("/teacher/sections/{sectionId}/report.pdf")
    @PreAuthorize("hasRole('DOCENTE')")
    @Operation(summary = "Reporte integral de una sección propia",
            description = "Genera un PDF con evaluaciones, promedios, asistencia y estado del acta")
    public ResponseEntity<byte[]> teacherSectionReport(@PathVariable Long sectionId,
                                                       HttpServletRequest request) {
        DtoReporteExportacion report = reportPdfService.exportarReporteSeccion(
                sectionId, clientIp(request), request.getHeader("User-Agent"));
        return pdfResponse(report);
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

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
