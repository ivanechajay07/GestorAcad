package com.gestoracad.service.impl;

import com.gestoracad.audit.AccionAuditoria;
import com.gestoracad.dto.DtoActa;
import com.gestoracad.dto.DtoActaPreview;
import com.gestoracad.dto.DtoAsistencia;
import com.gestoracad.dto.DtoEvaluacion;
import com.gestoracad.dto.DtoPortalEstudiante;
import com.gestoracad.dto.DtoReporteExportacion;
import com.gestoracad.dto.DtoSeccionDocente;
import com.gestoracad.dto.DtoUniversidad;
import com.gestoracad.exception.ExcepcionRecursoNoEncontrado;
import com.gestoracad.security.UtilidadesSeguridad;
import com.gestoracad.service.ServicioAuditoria;
import com.gestoracad.service.ServicioEvaluacionAcademica;
import com.gestoracad.service.ServicioPortalAcademico;
import com.gestoracad.service.ServicioPortalDocente;
import com.gestoracad.service.ServicioReportesPdf;
import com.gestoracad.service.ServicioUniversidad;
import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Genera el acta de evaluación en PDF con cabecera institucional,
 * resultados por estudiante y espacio de firmas.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Service
public class ServicioReportesPdfImpl implements ServicioReportesPdf {

    private static final Color PRIMARY = new Color(29, 78, 216);
    private static final Color INK = new Color(15, 23, 42);
    private static final Color MUTED = new Color(100, 116, 139);
    private static final Color BORDER = new Color(203, 213, 225);
    private static final Color SOFT = new Color(241, 245, 249);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final Font BRAND = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 15, Font.BOLD, PRIMARY);
    private static final Font TITLE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 17, Font.BOLD, INK);
    private static final Font SUBTITLE = FontFactory.getFont(FontFactory.HELVETICA, 9, Font.NORMAL, MUTED);
    private static final Font LABEL = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Font.BOLD, MUTED);
    private static final Font VALUE = FontFactory.getFont(FontFactory.HELVETICA, 9, Font.NORMAL, INK);
    private static final Font TABLE_HEAD = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Font.BOLD, Color.WHITE);
    private static final Font TABLE_CELL = FontFactory.getFont(FontFactory.HELVETICA, 8, Font.NORMAL, INK);
    private static final Font NOTE = FontFactory.getFont(FontFactory.HELVETICA, 7.5f, Font.NORMAL, MUTED);

    private final ServicioEvaluacionAcademica evaluationService;
    private final ServicioUniversidad universityService;
    private final ServicioAuditoria auditService;
    private final ServicioPortalAcademico portalService;
    private final ServicioPortalDocente teacherPortalService;

    public ServicioReportesPdfImpl(ServicioEvaluacionAcademica evaluationService,
                                   ServicioUniversidad universityService,
                                   ServicioAuditoria auditService,
                                   ServicioPortalAcademico portalService,
                                   ServicioPortalDocente teacherPortalService) {
        this.evaluationService = evaluationService;
        this.universityService = universityService;
        this.auditService = auditService;
        this.portalService = portalService;
        this.teacherPortalService = teacherPortalService;
    }

    @Override
    @Transactional(readOnly = true)
    public DtoReporteExportacion exportarActa(Long sectionId, String clientIp, String userAgent) {
        DtoActa acta = evaluationService.getActa(sectionId);
        return buildActaExport(acta, sectionId, "/api/v1/reports/sections/" + sectionId + "/acta.pdf",
                clientIp, userAgent);
    }

    @Override
    @Transactional(readOnly = true)
    public DtoReporteExportacion exportarActaDocente(Long sectionId, String clientIp, String userAgent) {
        // getActa del portal docente valida que la sección pertenezca al docente autenticado.
        DtoActa acta = teacherPortalService.getActa(sectionId);
        return buildActaExport(acta, sectionId, "/api/v1/portal/teacher/sections/" + sectionId + "/acta.pdf",
                clientIp, userAgent);
    }

    private DtoReporteExportacion buildActaExport(DtoActa acta, Long sectionId, String endpoint,
                                                   String clientIp, String userAgent) {
        byte[] content = renderActa(acta);
        auditService.log(
                UtilidadesSeguridad.getCurrentUsername(),
                AccionAuditoria.EXPORT,
                "REPORTES",
                "Exportación del acta de evaluación de la sección " + acta.getCourseCode() + "-" + acta.getSectionCode(),
                endpoint,
                "GET",
                clientIp,
                "SUCCESS",
                userAgent,
                "tb_actas",
                acta.getId());
        String filename = "acta_" + safe(acta.getCourseCode()) + "-" + safe(acta.getSectionCode())
                + "_" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + ".pdf";
        return new DtoReporteExportacion(filename, content);
    }

    @Override
    @Transactional(readOnly = true)
    public DtoReporteExportacion exportarConstanciaEstudiante(Long sectionId, String clientIp, String userAgent) {
        DtoPortalEstudiante student = portalService.getStudentSummary();
        DtoPortalEstudiante.Curso course = portalService.getStudentHistory().stream()
                .filter(item -> sectionId.equals(item.getSectionId()))
                .findFirst()
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado(
                        "Constancia de notas", "sección", sectionId));

        byte[] content = renderConstancia(student, course);
        auditService.log(
                UtilidadesSeguridad.getCurrentUsername(),
                AccionAuditoria.EXPORT,
                "PORTALES",
                "Exportación de la constancia de notas de " + course.getCourseCode() + "-" + course.getSectionCode(),
                "/api/v1/portal/student/sections/" + sectionId + "/constancia.pdf",
                "GET",
                clientIp,
                "SUCCESS",
                userAgent,
                "tb_secciones",
                sectionId);
        String filename = "constancia_notas_" + safe(course.getCourseCode()) + "-" + safe(course.getSectionCode())
                + "_" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + ".pdf";
        return new DtoReporteExportacion(filename, content);
    }

    @Override
    @Transactional(readOnly = true)
    public DtoReporteExportacion exportarReporteAvance(String clientIp, String userAgent) {
        DtoPortalEstudiante student = portalService.getStudentSummary();
        byte[] content = renderReporteAvance(student);
        auditService.log(
                UtilidadesSeguridad.getCurrentUsername(),
                AccionAuditoria.EXPORT,
                "PORTALES",
                "Exportación del reporte de avance académico del estudiante " + student.getCode(),
                "/api/v1/portal/student/report.pdf",
                "GET",
                clientIp,
                "SUCCESS",
                userAgent,
                "tb_estudiantes",
                null);
        String filename = "reporte_avance_" + safe(student.getCode())
                + "_" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + ".pdf";
        return new DtoReporteExportacion(filename, content);
    }

    @Override
    @Transactional(readOnly = true)
    public DtoReporteExportacion exportarConstanciaMatricula(String clientIp, String userAgent) {
        DtoPortalEstudiante student = portalService.getStudentSummary();
        byte[] content = renderConstanciaMatricula(student);
        auditService.log(
                UtilidadesSeguridad.getCurrentUsername(),
                AccionAuditoria.EXPORT,
                "PORTALES",
                "Constancia de matrícula del estudiante " + student.getCode(),
                "/api/v1/portal/student/enrollment.pdf",
                "GET",
                clientIp,
                "SUCCESS",
                userAgent,
                "tb_estudiantes",
                null);
        String filename = "constancia_matricula_" + safe(student.getCode())
                + "_" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + ".pdf";
        return new DtoReporteExportacion(filename, content);
    }

    private byte[] renderConstanciaMatricula(DtoPortalEstudiante student) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 42, 42, 42, 56);
        PdfWriter writer = PdfWriter.getInstance(document, output);
        writer.setPageEvent(new PdfPageEventHelper() {
            @Override
            public void onEndPage(PdfWriter pdfWriter, Document pdfDocument) {
                Phrase footer = new Phrase(
                        "Documento generado automáticamente por el Gestor Académico Virtual · "
                                + LocalDateTime.now().format(DATE_TIME),
                        NOTE);
                ColumnText.showTextAligned(pdfWriter.getDirectContent(), Element.ALIGN_CENTER,
                        footer, PageSize.A4.getWidth() / 2, 24, 0);
            }
        });
        document.open();

        DtoUniversidad university = activeUniversity();
        String institution = university != null && university.getName() != null
                ? university.getName()
                : "Institución académica";
        String taxId = university != null && university.getTaxId() != null
                ? "RUC " + university.getTaxId()
                : "";

        Paragraph brand = new Paragraph(institution, BRAND);
        brand.setSpacingAfter(2);
        document.add(brand);
        Paragraph legend = new Paragraph("Sistema de Gestión Académica" + (taxId.isBlank() ? "" : " · " + taxId), SUBTITLE);
        legend.setSpacingAfter(18);
        document.add(legend);

        Paragraph title = new Paragraph("CONSTANCIA DE MATRÍCULA", TITLE);
        title.setSpacingAfter(6);
        document.add(title);

        String period = student.getCourses().isEmpty()
                ? "el periodo vigente"
                : student.getCourses().get(0).getPeriodCode();
        Paragraph body = new Paragraph(
                "La institución hace constar que " + value(student.getFirstName()) + " "
                        + value(student.getLastName()) + ", identificado con el código "
                        + value(student.getCode()) + ", se encuentra matriculado en "
                        + value(student.getCareer()) + " durante el periodo " + value(period) + ".",
                VALUE);
        body.setLeading(14);
        body.setSpacingAfter(16);
        document.add(body);

        PdfPTable meta = new PdfPTable(new float[]{1.2f, 2.2f, 1.2f, 2.2f});
        meta.setWidthPercentage(100);
        meta.setSpacingAfter(14);
        addMeta(meta, "Código", value(student.getCode()));
        addMeta(meta, "Ciclo", student.getCurrentCycle() == null ? "—" : String.valueOf(student.getCurrentCycle()));
        addMeta(meta, "Condición", statusLabel(student.getCondition()));
        addMeta(meta, "Facultad", value(student.getFaculty()));
        addMeta(meta, "Créditos aprobados", student.getApprovedCredits() == null
                ? "—" : String.valueOf(student.getApprovedCredits()));
        addMeta(meta, "Promedio ponderado", average(student.getWeightedAverage()));
        addMeta(meta, "Cursos matriculados", String.valueOf(student.getCourses().size()));
        addMeta(meta, "Emitida", LocalDate.now().toString());
        document.add(meta);

        Paragraph coursesTitle = new Paragraph("CURSOS MATRICULADOS", LABEL);
        coursesTitle.setSpacingAfter(6);
        document.add(coursesTitle);

        PdfPTable table = new PdfPTable(new float[]{1.3f, 3.2f, 1.0f, 2.4f, 1.0f, 1.3f});
        table.setWidthPercentage(100);
        table.setHeaderRows(1);
        header(table, "Código");
        header(table, "Curso");
        header(table, "Sección");
        header(table, "Docente");
        header(table, "Créditos");
        header(table, "Estado");
        if (student.getCourses().isEmpty()) {
            PdfPCell empty = new PdfPCell(new Phrase("Sin cursos matriculados en el periodo vigente.", TABLE_CELL));
            empty.setColspan(6);
            empty.setPadding(12);
            empty.setBorderColor(BORDER);
            empty.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(empty);
        } else {
            boolean alternate = false;
            for (DtoPortalEstudiante.Curso course : student.getCourses()) {
                cell(table, value(course.getCourseCode()), alternate, Element.ALIGN_LEFT);
                cell(table, value(course.getCourseName()), alternate, Element.ALIGN_LEFT);
                cell(table, value(course.getSectionCode()), alternate, Element.ALIGN_CENTER);
                cell(table, value(course.getTeacherName()), alternate, Element.ALIGN_LEFT);
                cell(table, String.valueOf(course.getCredits()), alternate, Element.ALIGN_CENTER);
                cell(table, statusLabel(course.getStatus()), alternate, Element.ALIGN_CENTER);
                alternate = !alternate;
            }
        }
        document.add(table);

        Paragraph note = new Paragraph(
                "La presente constancia se expide a solicitud del interesado para los fines que estime convenientes. "
                        + "La información corresponde al periodo " + value(period) + ".",
                NOTE);
        note.setSpacingBefore(12);
        document.add(note);

        PdfPTable signature = new PdfPTable(1);
        signature.setWidthPercentage(45);
        signature.setHorizontalAlignment(Element.ALIGN_RIGHT);
        signature.setSpacingBefore(44);
        signature(signature, "Secretaría Académica");
        document.add(signature);

        document.close();
        return output.toByteArray();
    }

    @Override
    @Transactional(readOnly = true)
    public DtoReporteExportacion exportarReporteSeccion(Long sectionId, String clientIp, String userAgent) {
        DtoSeccionDocente section = teacherPortalService.getSection(sectionId);
        DtoActaPreview preview = portalService.getTeacherActaPreview(sectionId);
        DtoActa acta = teacherPortalService.getActa(sectionId);
        List<DtoEvaluacion> evaluations = teacherPortalService.getEvaluations(sectionId);
        List<DtoAsistencia> attendance = teacherPortalService.getAttendanceHistory(sectionId);

        byte[] content = renderReporteSeccion(section, preview, acta, evaluations, attendance);
        auditService.log(
                UtilidadesSeguridad.getCurrentUsername(),
                AccionAuditoria.EXPORT,
                "REPORTES",
                "Exportación del reporte de la sección " + section.getCourseCode() + "-" + section.getSectionCode(),
                "/api/v1/portal/teacher/sections/" + sectionId + "/report.pdf",
                "GET",
                clientIp,
                "SUCCESS",
                userAgent,
                "tb_secciones",
                sectionId);
        String filename = "reporte_seccion_" + safe(section.getCourseCode()) + "-" + safe(section.getSectionCode())
                + "_" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + ".pdf";
        return new DtoReporteExportacion(filename, content);
    }

    private byte[] renderReporteSeccion(DtoSeccionDocente section,
                                        DtoActaPreview preview,
                                        DtoActa acta,
                                        List<DtoEvaluacion> evaluations,
                                        List<DtoAsistencia> attendance) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 42, 42, 42, 56);
        PdfWriter writer = PdfWriter.getInstance(document, output);
        writer.setPageEvent(new PdfPageEventHelper() {
            @Override
            public void onEndPage(PdfWriter pdfWriter, Document pdfDocument) {
                Phrase footer = new Phrase(
                        "Reporte de sección generado por el Gestor Académico Virtual · "
                                + LocalDateTime.now().format(DATE_TIME),
                        NOTE);
                ColumnText.showTextAligned(pdfWriter.getDirectContent(), Element.ALIGN_CENTER,
                        footer, PageSize.A4.getWidth() / 2, 24, 0);
            }
        });
        document.open();

        DtoUniversidad university = activeUniversity();
        String institution = university != null && university.getName() != null
                ? university.getName()
                : "Institución académica";
        String taxId = university != null && university.getTaxId() != null
                ? "RUC " + university.getTaxId()
                : "";

        Paragraph brand = new Paragraph(institution, BRAND);
        brand.setSpacingAfter(2);
        document.add(brand);
        Paragraph legend = new Paragraph("Sistema de Gestión Académica" + (taxId.isBlank() ? "" : " · " + taxId), SUBTITLE);
        legend.setSpacingAfter(14);
        document.add(legend);

        Paragraph title = new Paragraph("REPORTE DE SECCIÓN", TITLE);
        title.setSpacingAfter(2);
        document.add(title);
        Paragraph subtitle = new Paragraph(
                "Sección " + value(section.getSectionCode()) + " · " + value(section.getCourseCode())
                        + " · " + value(section.getCourseName()),
                SUBTITLE);
        subtitle.setSpacingAfter(14);
        document.add(subtitle);

        PdfPTable meta = new PdfPTable(new float[]{1.3f, 1.8f, 1.3f, 1.8f});
        meta.setWidthPercentage(100);
        meta.setSpacingAfter(14);
        addMeta(meta, "Periodo", value(section.getPeriodCode()));
        addMeta(meta, "Horario", value(section.getSchedule()));
        addMeta(meta, "Acta", statusLabel(acta.getStatus()));
        addMeta(meta, "Estudiantes", String.valueOf(preview.getStudents().size()));
        addMeta(meta, "Evaluaciones", String.valueOf(evaluations.size()));
        addMeta(meta, "Peso acumulado", weight(preview.getTotalWeight()));
        addMeta(meta, "Nota mínima", average(preview.getMinimumGrade()));
        addMeta(meta, "Generado", LocalDateTime.now().format(DATE_TIME));
        document.add(meta);

        Paragraph evaluationsTitle = new Paragraph("EVALUACIONES DE LA SECCIÓN", LABEL);
        evaluationsTitle.setSpacingAfter(6);
        document.add(evaluationsTitle);

        PdfPTable evaluationTable = new PdfPTable(new float[]{3.2f, 1.4f, 1.2f, 1.5f, 1.2f});
        evaluationTable.setWidthPercentage(100);
        evaluationTable.setHeaderRows(1);
        header(evaluationTable, "Evaluación");
        header(evaluationTable, "Tipo");
        header(evaluationTable, "Peso");
        header(evaluationTable, "Fecha");
        header(evaluationTable, "Nota máx.");
        if (evaluations.isEmpty()) {
            PdfPCell empty = new PdfPCell(new Phrase("Sin evaluaciones registradas.", TABLE_CELL));
            empty.setColspan(5);
            empty.setPadding(10);
            empty.setBorderColor(BORDER);
            empty.setHorizontalAlignment(Element.ALIGN_CENTER);
            evaluationTable.addCell(empty);
        } else {
            boolean alternate = false;
            for (DtoEvaluacion evaluation : evaluations) {
                cell(evaluationTable, value(evaluation.getName()), alternate, Element.ALIGN_LEFT);
                cell(evaluationTable, typeLabel(evaluation.getType()), alternate, Element.ALIGN_LEFT);
                cell(evaluationTable, weight(evaluation.getWeight()), alternate, Element.ALIGN_CENTER);
                cell(evaluationTable, evaluation.getDate() == null ? "—" : evaluation.getDate().toString(),
                        alternate, Element.ALIGN_CENTER);
                cell(evaluationTable, average(evaluation.getMaxScore()), alternate, Element.ALIGN_CENTER);
                alternate = !alternate;
            }
        }
        evaluationTable.setSpacingAfter(16);
        document.add(evaluationTable);

        Paragraph studentsTitle = new Paragraph("RESUMEN DE ESTUDIANTES", LABEL);
        studentsTitle.setSpacingAfter(6);
        document.add(studentsTitle);

        Map<Long, int[]> totals = new HashMap<>();
        for (DtoAsistencia record : attendance) {
            if (record.getStudentId() == null || record.getStatus() == null) continue;
            int[] counts = totals.computeIfAbsent(record.getStudentId(), key -> new int[4]);
            counts[0]++;
            switch (record.getStatus().toUpperCase()) {
                case "JUSTIFICADO" -> counts[2]++;
                case "TARDANZA" -> counts[3]++;
                default -> counts[1]++;
            }
        }

        PdfPTable table = new PdfPTable(new float[]{1.2f, 3.1f, 1.2f, 1.2f, 1.3f, 1.4f});
        table.setWidthPercentage(100);
        table.setHeaderRows(1);
        header(table, "Código");
        header(table, "Estudiante");
        header(table, "Calificadas");
        header(table, "Promedio");
        header(table, "Asistencia");
        header(table, "Condición");
        if (preview.getStudents().isEmpty()) {
            PdfPCell empty = new PdfPCell(new Phrase("Sin estudiantes matriculados.", TABLE_CELL));
            empty.setColspan(6);
            empty.setPadding(12);
            empty.setBorderColor(BORDER);
            empty.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(empty);
        } else {
            boolean alternate = false;
            for (DtoActaPreview.Student student : preview.getStudents()) {
                int[] counts = totals.get(student.getStudentId());
                String attendanceValue = "—";
                if (counts != null && counts[0] > 0) {
                    int attended = counts[1] + counts[2] + counts[3];
                    attendanceValue = Math.round((attended * 100f) / counts[0]) + "%";
                }
                String condition;
                if (student.getAverage() == null) {
                    condition = "Sin notas";
                } else if (!preview.isComplete()) {
                    condition = "Preliminar";
                } else if (Boolean.TRUE.equals(student.getApproved())) {
                    condition = "Aprobado";
                } else {
                    condition = "Desaprobado";
                }
                cell(table, value(student.getStudentCode()), alternate, Element.ALIGN_LEFT);
                cell(table, value(student.getStudentName()), alternate, Element.ALIGN_LEFT);
                cell(table, student.getGradedCount() + "/" + evaluations.size(), alternate, Element.ALIGN_CENTER);
                cell(table, average(student.getAverage()), alternate, Element.ALIGN_CENTER);
                cell(table, attendanceValue, alternate, Element.ALIGN_CENTER);
                cell(table, condition, alternate, Element.ALIGN_CENTER);
                alternate = !alternate;
            }
        }
        document.add(table);

        Paragraph note = new Paragraph(
                "El promedio se calcula con las evaluaciones ponderadas de la sección. "
                        + "La asistencia considera presentes, tardanzas y justificaciones. "
                        + (preview.isComplete()
                        ? "El peso acumulado alcanza el 100 %."
                        : "El acta aún es preliminar: el peso acumulado es " + weight(preview.getTotalWeight()) + "."),
                NOTE);
        note.setSpacingBefore(10);
        document.add(note);

        document.close();
        return output.toByteArray();
    }

    private byte[] renderReporteAvance(DtoPortalEstudiante student) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 42, 42, 42, 56);
        PdfWriter writer = PdfWriter.getInstance(document, output);
        writer.setPageEvent(new PdfPageEventHelper() {
            @Override
            public void onEndPage(PdfWriter pdfWriter, Document pdfDocument) {
                Phrase footer = new Phrase(
                        "Documento generado automáticamente por el Gestor Académico Virtual · "
                                + LocalDateTime.now().format(DATE_TIME),
                        NOTE);
                ColumnText.showTextAligned(pdfWriter.getDirectContent(), Element.ALIGN_CENTER,
                        footer, PageSize.A4.getWidth() / 2, 24, 0);
            }
        });
        document.open();

        DtoUniversidad university = activeUniversity();
        String institution = university != null && university.getName() != null
                ? university.getName()
                : "Institución académica";
        String taxId = university != null && university.getTaxId() != null
                ? "RUC " + university.getTaxId()
                : "";

        Paragraph brand = new Paragraph(institution, BRAND);
        brand.setSpacingAfter(2);
        document.add(brand);
        Paragraph legend = new Paragraph("Sistema de Gestión Académica" + (taxId.isBlank() ? "" : " · " + taxId), SUBTITLE);
        legend.setSpacingAfter(14);
        document.add(legend);

        Paragraph title = new Paragraph("REPORTE DE AVANCE ACADÉMICO", TITLE);
        title.setSpacingAfter(2);
        document.add(title);
        Paragraph subtitle = new Paragraph("Resumen del estudiante y de su matrícula vigente", SUBTITLE);
        subtitle.setSpacingAfter(14);
        document.add(subtitle);

        String fullName = ((student.getFirstName() == null ? "" : student.getFirstName()) + " "
                + (student.getLastName() == null ? "" : student.getLastName())).trim();
        PdfPTable meta = new PdfPTable(new float[]{1.1f, 2.4f, 1.1f, 2.4f});
        meta.setWidthPercentage(100);
        meta.setSpacingAfter(10);
        addMeta(meta, "Estudiante", value(fullName));
        addMeta(meta, "Código", value(student.getCode()));
        addMeta(meta, "Carrera", value(student.getCareer()));
        addMeta(meta, "Facultad", value(student.getFaculty()));
        addMeta(meta, "Ciclo", student.getCurrentCycle() == null ? "—" : String.valueOf(student.getCurrentCycle()));
        addMeta(meta, "Condición", value(student.getCondition()));
        addMeta(meta, "Promedio ponderado", average(student.getWeightedAverage()));
        addMeta(meta, "Créditos aprobados", student.getApprovedCredits() == null ? "—" : String.valueOf(student.getApprovedCredits()));
        document.add(meta);

        if (student.getPlan() != null) {
            DtoPortalEstudiante.Plan plan = student.getPlan();
            Paragraph planTitle = new Paragraph("AVANCE DE MALLA CURRICULAR", LABEL);
            planTitle.setSpacingBefore(4);
            planTitle.setSpacingAfter(4);
            document.add(planTitle);
            PdfPTable planSummary = new PdfPTable(new float[]{1.4f, 1.4f, 1.4f, 1.4f});
            planSummary.setWidthPercentage(100);
            planSummary.setSpacingAfter(10);
            addMeta(planSummary, "Plan", value(plan.getName()));
            addMeta(planSummary, "Créditos aprobados", plan.getApprovedCredits() + " / " + plan.getTotalCredits());
            addMeta(planSummary, "Avance", plan.getProgressPercent() + "%");
            addMeta(planSummary, "Nota mínima", average(student.getMinimumGrade()));
            document.add(planSummary);

            PdfPTable planTable = new PdfPTable(new float[]{1.1f, 3.6f, 1f, 1.4f, 1.4f});
            planTable.setWidthPercentage(100);
            planTable.setHeaderRows(1);
            header(planTable, "Ciclo");
            header(planTable, "Curso");
            header(planTable, "Créditos");
            header(planTable, "Tipo");
            header(planTable, "Estado");
            boolean alternate = false;
            for (DtoPortalEstudiante.PlanCourse course : plan.getCourses()) {
                cell(planTable, String.valueOf(course.getCycle()), alternate, Element.ALIGN_CENTER);
                cell(planTable, value(course.getCourseCode()) + " · " + value(course.getCourseName()), alternate, Element.ALIGN_LEFT);
                cell(planTable, String.valueOf(course.getCredits()), alternate, Element.ALIGN_CENTER);
                cell(planTable, course.isMandatory() ? "Obligatorio" : "Electivo", alternate, Element.ALIGN_CENTER);
                cell(planTable, statusLabel(course.getStatus()), alternate, Element.ALIGN_CENTER);
                alternate = !alternate;
            }
            document.add(planTable);
            Paragraph space = new Paragraph(" ", NOTE);
            space.setSpacingAfter(6);
            document.add(space);
        }

        Paragraph coursesTitle = new Paragraph("MATRÍCULA VIGENTE", LABEL);
        coursesTitle.setSpacingBefore(6);
        coursesTitle.setSpacingAfter(4);
        document.add(coursesTitle);

        PdfPTable courses = new PdfPTable(new float[]{1f, 2.7f, .8f, .8f, 1.8f, 1.2f, 1.1f});
        courses.setWidthPercentage(100);
        courses.setHeaderRows(1);
        header(courses, "Periodo");
        header(courses, "Curso");
        header(courses, "Secc.");
        header(courses, "Créd.");
        header(courses, "Docente");
        header(courses, "Promedio");
        header(courses, "Acta");

        if (student.getCourses().isEmpty()) {
            PdfPCell empty = new PdfPCell(new Phrase("Sin cursos matriculados en el periodo vigente.", TABLE_CELL));
            empty.setColspan(7);
            empty.setPadding(12);
            empty.setBorderColor(BORDER);
            empty.setHorizontalAlignment(Element.ALIGN_CENTER);
            courses.addCell(empty);
        } else {
            boolean alternate = false;
            for (DtoPortalEstudiante.Curso course : student.getCourses()) {
                cell(courses, value(course.getPeriodCode()), alternate, Element.ALIGN_LEFT);
                cell(courses, value(course.getCourseCode()) + " · " + value(course.getCourseName()), alternate, Element.ALIGN_LEFT);
                cell(courses, value(course.getSectionCode()), alternate, Element.ALIGN_CENTER);
                cell(courses, String.valueOf(course.getCredits()), alternate, Element.ALIGN_CENTER);
                cell(courses, value(course.getTeacherName()), alternate, Element.ALIGN_LEFT);
                cell(courses, course.getAverage() == null ? "En curso" : average(course.getAverage()), alternate, Element.ALIGN_CENTER);
                cell(courses, statusLabel(course.getActaStatus()), alternate, Element.ALIGN_CENTER);
                alternate = !alternate;
            }
        }
        document.add(courses);

        Paragraph note = new Paragraph(
                "Reporte informativo generado desde el portal del estudiante. "
                        + "El avance de malla se calcula con los cursos aprobados del plan activo. "
                        + "La nota mínima aprobatoria configurada es "
                        + average(student.getMinimumGrade()) + ".",
                NOTE);
        note.setSpacingBefore(10);
        document.add(note);

        document.close();
        return output.toByteArray();
    }

    private byte[] renderConstancia(DtoPortalEstudiante student, DtoPortalEstudiante.Curso course) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 42, 42, 42, 56);
        PdfWriter writer = PdfWriter.getInstance(document, output);
        writer.setPageEvent(new PdfPageEventHelper() {
            @Override
            public void onEndPage(PdfWriter pdfWriter, Document pdfDocument) {
                Phrase footer = new Phrase(
                        "Documento generado automáticamente por el Gestor Académico Virtual · "
                                + LocalDateTime.now().format(DATE_TIME),
                        NOTE);
                ColumnText.showTextAligned(pdfWriter.getDirectContent(), Element.ALIGN_CENTER,
                        footer, PageSize.A4.getWidth() / 2, 24, 0);
            }
        });
        document.open();

        DtoUniversidad university = activeUniversity();
        String institution = university != null && university.getName() != null
                ? university.getName()
                : "Institución académica";
        String taxId = university != null && university.getTaxId() != null
                ? "RUC " + university.getTaxId()
                : "";

        Paragraph brand = new Paragraph(institution, BRAND);
        brand.setSpacingAfter(2);
        document.add(brand);
        Paragraph legend = new Paragraph("Sistema de Gestión Académica" + (taxId.isBlank() ? "" : " · " + taxId), SUBTITLE);
        legend.setSpacingAfter(14);
        document.add(legend);

        Paragraph title = new Paragraph("CONSTANCIA DE NOTAS", TITLE);
        title.setSpacingAfter(2);
        document.add(title);
        Paragraph subtitle = new Paragraph(
                "Sección " + value(course.getSectionCode()) + " · " + value(course.getCourseCode())
                        + " · " + value(course.getCourseName()),
                SUBTITLE);
        subtitle.setSpacingAfter(14);
        document.add(subtitle);

        String fullName = ((student.getFirstName() == null ? "" : student.getFirstName()) + " "
                + (student.getLastName() == null ? "" : student.getLastName())).trim();

        PdfPTable studentMeta = new PdfPTable(new float[]{1.1f, 2.4f, 1.1f, 2.4f});
        studentMeta.setWidthPercentage(100);
        studentMeta.setSpacingAfter(10);
        addMeta(studentMeta, "Estudiante", value(fullName));
        addMeta(studentMeta, "Código", value(student.getCode()));
        addMeta(studentMeta, "Carrera", value(student.getCareer()));
        addMeta(studentMeta, "Facultad", value(student.getFaculty()));
        document.add(studentMeta);

        PdfPTable courseMeta = new PdfPTable(new float[]{1.1f, 2.4f, 1.1f, 2.4f});
        courseMeta.setWidthPercentage(100);
        courseMeta.setSpacingAfter(14);
        addMeta(courseMeta, "Periodo", value(course.getPeriodCode()));
        addMeta(courseMeta, "Curso", value(course.getCourseCode()) + " · " + value(course.getCourseName()));
        addMeta(courseMeta, "Sección", value(course.getSectionCode()));
        addMeta(courseMeta, "Créditos", String.valueOf(course.getCredits()));
        addMeta(courseMeta, "Docente", value(course.getTeacherName()));
        addMeta(courseMeta, "Horario", value(course.getSchedule()));
        addMeta(courseMeta, "Acta", value(course.getActaStatus()));
        addMeta(courseMeta, "Emitido", DATE_TIME.format(LocalDateTime.now()));
        document.add(courseMeta);

        PdfPTable table = new PdfPTable(new float[]{3.2f, 1.4f, 1.1f, 1.1f, 1.1f});
        table.setWidthPercentage(100);
        table.setHeaderRows(1);
        header(table, "Evaluación");
        header(table, "Tipo");
        header(table, "Peso");
        header(table, "Nota");
        header(table, "Máximo");

        if (course.getGrades().isEmpty()) {
            PdfPCell empty = new PdfPCell(new Phrase("Sin evaluaciones registradas.", TABLE_CELL));
            empty.setColspan(5);
            empty.setPadding(12);
            empty.setBorderColor(BORDER);
            empty.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(empty);
        } else {
            boolean alternate = false;
            for (DtoPortalEstudiante.Nota grade : course.getGrades()) {
                cell(table, value(grade.getEvaluationName()), alternate, Element.ALIGN_LEFT);
                cell(table, typeLabel(grade.getType()), alternate, Element.ALIGN_LEFT);
                cell(table, weight(grade.getWeight()), alternate, Element.ALIGN_CENTER);
                cell(table, average(grade.getScore()), alternate, Element.ALIGN_CENTER);
                cell(table, average(grade.getMaxScore()), alternate, Element.ALIGN_CENTER);
                alternate = !alternate;
            }
        }
        document.add(table);

        BigDecimal totalWeight = course.getGrades().stream()
                .map(grade -> grade.getWeight() == null ? BigDecimal.ZERO : grade.getWeight())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        String averageText = course.getAverage() == null ? "En curso" : average(course.getAverage());
        Paragraph summary = new Paragraph(
                "Promedio: " + averageText
                        + "    ·    Asistencia: " + course.getPresent() + " P · "
                        + course.getAbsent() + " A · " + course.getLate() + " T"
                        + "    ·    Peso acumulado: " + weight(totalWeight),
                VALUE);
        summary.setSpacingBefore(10);
        document.add(summary);

        boolean closed = "CERRADA".equalsIgnoreCase(course.getActaStatus());
        Paragraph note = new Paragraph(
                "Documento informativo generado desde el portal del estudiante. "
                        + (closed
                        ? "El acta está cerrada y las notas son definitivas."
                        : "El acta está abierta y las notas pueden actualizarse."),
                NOTE);
        note.setSpacingBefore(10);
        document.add(note);

        document.close();
        return output.toByteArray();
    }

    private byte[] renderActa(DtoActa acta) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 42, 42, 42, 56);
        PdfWriter writer = PdfWriter.getInstance(document, output);
        writer.setPageEvent(new PdfPageEventHelper() {
            @Override
            public void onEndPage(PdfWriter pdfWriter, Document pdfDocument) {
                Phrase footer = new Phrase(
                        "Documento generado automáticamente por el Gestor Académico Virtual · "
                                + LocalDateTime.now().format(DATE_TIME),
                        NOTE);
                ColumnText.showTextAligned(pdfWriter.getDirectContent(), Element.ALIGN_CENTER,
                        footer, PageSize.A4.getWidth() / 2, 24, 0);
            }
        });
        document.open();

        DtoUniversidad university = activeUniversity();
        String institution = university != null && university.getName() != null
                ? university.getName()
                : "Institución académica";
        String taxId = university != null && university.getTaxId() != null
                ? "RUC " + university.getTaxId()
                : "";

        Paragraph brand = new Paragraph(institution, BRAND);
        brand.setSpacingAfter(2);
        document.add(brand);
        Paragraph legend = new Paragraph("Sistema de Gestión Académica" + (taxId.isBlank() ? "" : " · " + taxId), SUBTITLE);
        legend.setSpacingAfter(14);
        document.add(legend);

        Paragraph title = new Paragraph("ACTA DE EVALUACIÓN", TITLE);
        title.setSpacingAfter(2);
        document.add(title);
        Paragraph subtitle = new Paragraph(
                "Sección " + value(acta.getSectionCode()) + " · " + value(acta.getCourseCode()) + " · " + value(acta.getCourseName()),
                SUBTITLE);
        subtitle.setSpacingAfter(14);
        document.add(subtitle);

        PdfPTable meta = new PdfPTable(new float[]{1.2f, 2.2f, 1.2f, 2.2f});
        meta.setWidthPercentage(100);
        meta.setSpacingAfter(14);
        addMeta(meta, "Estado", value(acta.getStatus()));
        addMeta(meta, "Cierre", acta.getClosedAt() == null ? "—" : DATE_TIME.format(acta.getClosedAt()));
        addMeta(meta, "Cerrada por", value(acta.getClosedBy()));
        addMeta(meta, "Estudiantes", String.valueOf(acta.getDetails().size()));
        document.add(meta);

        PdfPTable table = new PdfPTable(new float[]{1.2f, 3.4f, 1.1f, 1.4f, 1f});
        table.setWidthPercentage(100);
        table.setHeaderRows(1);
        header(table, "Código");
        header(table, "Estudiante");
        header(table, "Promedio");
        header(table, "Condición");
        header(table, "Créditos");

        if (acta.getDetails().isEmpty()) {
            PdfPCell empty = new PdfPCell(new Phrase("Sin estudiantes registrados en el acta.", TABLE_CELL));
            empty.setColspan(5);
            empty.setPadding(12);
            empty.setBorderColor(BORDER);
            empty.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(empty);
        } else {
            boolean alternate = false;
            for (DtoActa.DtoActaDetalle detail : acta.getDetails()) {
                cell(table, value(detail.getStudentCode()), alternate, Element.ALIGN_LEFT);
                cell(table, value(detail.getStudentName()), alternate, Element.ALIGN_LEFT);
                cell(table, average(detail.getAverage()), alternate, Element.ALIGN_CENTER);
                cell(table, detail.isApproved() ? "Aprobado" : "Desaprobado", alternate, Element.ALIGN_CENTER);
                cell(table, String.valueOf(detail.getCredits()), alternate, Element.ALIGN_CENTER);
                alternate = !alternate;
            }
        }
        document.add(table);

        Paragraph note = new Paragraph(
                "El promedio se calcula con las evaluaciones ponderadas de la sección. "
                        + "Un acta cerrada bloquea la edición de notas, asistencia y evaluaciones.",
                NOTE);
        note.setSpacingBefore(10);
        document.add(note);

        PdfPTable signatures = new PdfPTable(3);
        signatures.setWidthPercentage(100);
        signatures.setSpacingBefore(42);
        signature(signatures, "Docente de la sección");
        signature(signatures, "Coordinación académica");
        signature(signatures, "Dirección de escuela");
        document.add(signatures);

        document.close();
        return output.toByteArray();
    }

    private void addMeta(PdfPTable table, String label, String value) {
        PdfPCell labelCell = new PdfPCell(new Phrase(label.toUpperCase(), LABEL));
        labelCell.setBorder(Rectangle.BOTTOM);
        labelCell.setBorderColor(BORDER);
        labelCell.setPadding(6);
        table.addCell(labelCell);
        PdfPCell valueCell = new PdfPCell(new Phrase(value, VALUE));
        valueCell.setBorder(Rectangle.BOTTOM);
        valueCell.setBorderColor(BORDER);
        valueCell.setPadding(6);
        table.addCell(valueCell);
    }

    private void header(PdfPTable table, String text) {
        PdfPCell cell = new PdfPCell(new Phrase(text, TABLE_HEAD));
        cell.setBackgroundColor(PRIMARY);
        cell.setBorderColor(PRIMARY);
        cell.setPadding(7);
        table.addCell(cell);
    }

    private void cell(PdfPTable table, String text, boolean alternate, int alignment) {
        PdfPCell cell = new PdfPCell(new Phrase(text, TABLE_CELL));
        cell.setBackgroundColor(alternate ? SOFT : Color.WHITE);
        cell.setBorderColor(BORDER);
        cell.setPadding(6);
        cell.setHorizontalAlignment(alignment);
        table.addCell(cell);
    }

    private void signature(PdfPTable table, String label) {
        PdfPCell cell = new PdfPCell(new Phrase(label, LABEL));
        cell.setBorder(Rectangle.TOP);
        cell.setBorderColor(BORDER);
        cell.setPaddingTop(26);
        cell.setPaddingBottom(4);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        table.addCell(cell);
    }

    private DtoUniversidad activeUniversity() {
        try {
            return universityService.getActiveUniversity();
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private String average(BigDecimal value) {
        return value == null ? "—" : value.stripTrailingZeros().toPlainString();
    }

    private String weight(BigDecimal value) {
        return value == null ? "—" : value.stripTrailingZeros().toPlainString() + "%";
    }

    private String typeLabel(String type) {
        if (type == null || type.isBlank()) return "Evaluación";
        return switch (type.trim().toUpperCase()) {
            case "PRACTICA" -> "Práctica";
            case "PARCIAL" -> "Parcial";
            case "FINAL" -> "Final";
            case "OTRO" -> "Otra";
            default -> type;
        };
    }

    private String statusLabel(String status) {
        if (status == null || status.isBlank()) return "—";
        return switch (status.trim().toUpperCase()) {
            case "APROBADO" -> "Aprobado";
            case "EN_CURSO" -> "En curso";
            case "PENDIENTE" -> "Pendiente";
            case "ABIERTA" -> "Abierta";
            case "CERRADA" -> "Cerrada";
            case "MATRICULADO" -> "Matriculado";
            case "RETIRADO" -> "Retirado";
            case "REGULAR" -> "Regular";
            case "OBSERVADO" -> "Observado";
            case "INGRESANTE" -> "Ingresante";
            case "TERCIO_SUPERIOR" -> "Tercio superior";
            case "QUINTO_SUPERIOR" -> "Quinto superior";
            default -> status;
        };
    }

    private String value(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }

    private String safe(String value) {
        return value == null ? "seccion" : value.replaceAll("[^A-Za-z0-9_-]", "");
    }
}
