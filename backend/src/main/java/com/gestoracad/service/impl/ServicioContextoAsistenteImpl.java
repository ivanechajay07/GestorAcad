package com.gestoracad.service.impl;

import com.gestoracad.dto.DtoConteoDashboard;
import com.gestoracad.dto.DtoEstadoCuenta;
import com.gestoracad.dto.DtoPeriodoDashboard;
import com.gestoracad.dto.DtoPortalDocente;
import com.gestoracad.dto.DtoPortalEstudiante;
import com.gestoracad.dto.DtoResumenDashboard;
import com.gestoracad.dto.DtoRespuestaAsistente;
import com.gestoracad.entity.Docente;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.PeriodoAcademico;
import com.gestoracad.repository.RepositorioCarrera;
import com.gestoracad.repository.RepositorioCurso;
import com.gestoracad.repository.RepositorioDocente;
import com.gestoracad.repository.RepositorioEstudiante;
import com.gestoracad.repository.RepositorioFacultad;
import com.gestoracad.repository.RepositorioMatricula;
import com.gestoracad.repository.RepositorioPeriodoAcademico;
import com.gestoracad.repository.RepositorioSolicitudAcademica;
import com.gestoracad.repository.RepositorioSolicitudDocente;
import com.gestoracad.security.UtilidadesSeguridad;
import com.gestoracad.service.ServicioContextoAsistente;
import com.gestoracad.service.ServicioPortalAcademico;
import com.gestoracad.service.ServicioResumenDashboard;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.StringJoiner;

/**
 * Respuestas del asistente basadas en los datos reales del portal del usuario.
 * Cada consulta se resuelve con la información que el propio rol tiene
 * autorizada; nunca se mezclan datos de otros portales.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Service
public class ServicioContextoAsistenteImpl implements ServicioContextoAsistente {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int MAX_ITEMS = 6;

    private final ServicioPortalAcademico portalService;
    private final ServicioResumenDashboard dashboardService;
    private final RepositorioCurso courseRepository;
    private final RepositorioEstudiante studentRepository;
    private final RepositorioDocente teacherRepository;
    private final RepositorioMatricula enrollmentRepository;
    private final RepositorioPeriodoAcademico periodRepository;
    private final RepositorioFacultad facultyRepository;
    private final RepositorioCarrera careerRepository;
    private final RepositorioSolicitudAcademica studentRequestRepository;
    private final RepositorioSolicitudDocente teacherRequestRepository;

    public ServicioContextoAsistenteImpl(ServicioPortalAcademico portalService,
                                         ServicioResumenDashboard dashboardService,
                                         RepositorioCurso courseRepository,
                                         RepositorioEstudiante studentRepository,
                                         RepositorioDocente teacherRepository,
                                         RepositorioMatricula enrollmentRepository,
                                         RepositorioPeriodoAcademico periodRepository,
                                         RepositorioFacultad facultyRepository,
                                         RepositorioCarrera careerRepository,
                                         RepositorioSolicitudAcademica studentRequestRepository,
                                         RepositorioSolicitudDocente teacherRequestRepository) {
        this.portalService = portalService;
        this.dashboardService = dashboardService;
        this.courseRepository = courseRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.periodRepository = periodRepository;
        this.facultyRepository = facultyRepository;
        this.careerRepository = careerRepository;
        this.studentRequestRepository = studentRequestRepository;
        this.teacherRequestRepository = teacherRequestRepository;
    }

    @Override
    public Optional<DtoRespuestaAsistente> answer(String question) {
        String normalized = normalize(question);
        if (normalized.isBlank()) {
            return Optional.empty();
        }
        if (isGreeting(normalized) || isCapabilitiesQuestion(normalized)) {
            return Optional.of(welcomeMessage());
        }
        if (UtilidadesSeguridad.hasAuthority("ROLE_ESTUDIANTE")) {
            return studentAnswer(normalized);
        }
        if (UtilidadesSeguridad.hasAuthority("ROLE_DOCENTE")) {
            return teacherAnswer(normalized);
        }
        if (UtilidadesSeguridad.hasAuthority("ROLE_UNIVERSIDAD")) {
            return adminAnswer(normalized);
        }
        return Optional.empty();
    }

    @Override
    public String describeLiveContext() {
        try {
            if (UtilidadesSeguridad.hasAuthority("ROLE_ESTUDIANTE")) {
                DtoPortalEstudiante student = portalService.getStudentSummary();
                return studentContext(student);
            }
            if (UtilidadesSeguridad.hasAuthority("ROLE_DOCENTE")) {
                DtoPortalDocente teacher = portalService.getTeacherSummary();
                return teacherContext(teacher);
            }
            if (UtilidadesSeguridad.hasAuthority("ROLE_UNIVERSIDAD")) {
                return adminContext();
            }
        } catch (RuntimeException exception) {
            return "El usuario " + UtilidadesSeguridad.getCurrentUsername()
                    + " no tiene una ficha académica vinculada.";
        }
        return null;
    }

    // ---------------------------------------------------------------------
    // Estudiante
    // ---------------------------------------------------------------------
    private Optional<DtoRespuestaAsistente> studentAnswer(String question) {
        DtoPortalEstudiante student;
        try {
            student = portalService.getStudentSummary();
        } catch (RuntimeException exception) {
            return Optional.of(contextAnswer(
                    "No encontré una ficha de estudiante vinculada a tu cuenta. "
                            + "Contacta a la administración para revisar tu registro.",
                    "Ficha del estudiante",
                    "La cuenta no tiene estudiante asociado."));
        }
        if (student == null) {
            return Optional.empty();
        }

        if (hasAny(question, "promedio", "nota", "calificacion", "rendimiento")) {
            return Optional.of(contextAnswer(studentGrades(student), "Notas del estudiante", "Promedio y evaluaciones registradas."));
        }
        if (hasAny(question, "credito", "avance", "plan", "malla")) {
            return Optional.of(contextAnswer(studentPlan(student), "Avance curricular", "Créditos y progreso del plan de estudios."));
        }
        if (hasAny(question, "asistencia", "falta", "tarde")) {
            return Optional.of(contextAnswer(studentAttendance(student), "Asistencia", "Registro de asistencia por curso."));
        }
        if (hasAny(question, "pago", "deuda", "cuenta", "pension")) {
            return Optional.of(contextAnswer(studentAccount(), "Estado de cuenta", "Pagos y obligaciones del estudiante."));
        }
        if (hasAny(question, "solicitud", "tramite", "constancia", "retiro", "cambio de seccion")) {
            return Optional.of(contextAnswer(
                    "Puedes revisar y crear solicitudes en Mi avance académico → Servicios → Solicitudes. "
                            + "Ahí verás el estado (pendiente, aprobada, rechazada o cancelada) y la respuesta de la administración.\n\n"
                            + "Las constancias de matrícula y notas están en la pestaña Constancias.",
                    "Trámites del estudiante",
                    "Servicios y solicitudes académicas."));
        }
        if (hasAny(question, "bandeja", "notificacion", "mensaje", "comunicado")) {
            return Optional.of(contextAnswer(
                    "Tu bandeja está en Mi avance académico → Bandeja. Allí se agrupan comunicados, notificaciones y mensajes con tus docentes; "
                            + "las notificaciones ahora se muestran paginadas para evitar duplicados.",
                    "Bandeja del estudiante",
                    "Comunicados, notificaciones y mensajes."));
        }
        if (hasAny(question, "curso", "matricula", "horario", "clase", "docente")) {
            return Optional.of(contextAnswer(studentCourses(student), "Cursos del periodo", "Matrícula, docentes y horarios vigentes."));
        }
        return Optional.empty();
    }

    private String studentGrades(DtoPortalEstudiante student) {
        StringBuilder answer = new StringBuilder();
        answer.append("Tu promedio ponderado es ")
                .append(formatNumber(student.getWeightedAverage()))
                .append(". Ciclo actual: ").append(student.getCurrentCycle())
                .append(". Condición: ").append(nullSafe(student.getCondition(), "REGULAR")).append(".\n");
        if (student.getMinimumGrade() != null) {
            answer.append("La nota mínima aprobatoria es ").append(formatNumber(student.getMinimumGrade())).append(".\n");
        }
        List<DtoPortalEstudiante.Curso> courses = student.getCourses();
        if (courses == null || courses.isEmpty()) {
            answer.append("\nNo tienes cursos matriculados en el periodo actual.");
            return answer.toString();
        }
        answer.append("\nCursos del periodo ").append(nullSafe(student.getPeriodCode(), "actual")).append(":\n");
        int shown = 0;
        for (DtoPortalEstudiante.Curso course : courses) {
            if (shown++ >= MAX_ITEMS) {
                answer.append("• … y ").append(courses.size() - MAX_ITEMS).append(" curso(s) más.\n");
                break;
            }
            answer.append("• ").append(course.getCourseCode()).append("-").append(course.getSectionCode())
                    .append(" · ").append(course.getCourseName())
                    .append(": promedio ")
                    .append(course.getAverage() == null ? "sin nota registrada" : formatNumber(course.getAverage()))
                    .append(".\n");
        }
        return answer.toString().trim();
    }

    private String studentPlan(DtoPortalEstudiante student) {
        DtoPortalEstudiante.Plan plan = student.getPlan();
        if (plan == null) {
            return "Tu plan de estudios aún no está registrado. La administración académica debe asignarte una malla curricular.";
        }
        return "Plan " + nullSafe(plan.getName(), plan.getCode()) + ".\n"
                + "Has aprobado " + plan.getApprovedCredits() + " de " + plan.getTotalCredits()
                + " créditos (" + plan.getProgressPercent() + " % de avance).\n"
                + "Ciclo actual: " + student.getCurrentCycle()
                + ". Créditos aprobados en tu ficha: " + student.getApprovedCredits() + ".";
    }

    private String studentAttendance(DtoPortalEstudiante student) {
        List<DtoPortalEstudiante.Curso> courses = student.getCourses();
        if (courses == null || courses.isEmpty()) {
            return "No tienes cursos matriculados en el periodo actual, por lo que aún no hay asistencia registrada.";
        }
        StringBuilder answer = new StringBuilder("Asistencia del periodo ")
                .append(nullSafe(student.getPeriodCode(), "actual")).append(":\n");
        int shown = 0;
        for (DtoPortalEstudiante.Curso course : courses) {
            long total = course.getPresent() + course.getAbsent() + course.getLate();
            if (total == 0) {
                continue;
            }
            if (shown++ >= MAX_ITEMS) {
                answer.append("• … y más cursos con registro.\n");
                break;
            }
            int rate = (int) Math.round((course.getPresent() * 100.0) / total);
            answer.append("• ").append(course.getCourseCode()).append("-").append(course.getSectionCode())
                    .append(": ").append(rate).append(" % de asistencia (")
                    .append(course.getPresent()).append(" presentes, ")
                    .append(course.getAbsent()).append(" ausentes, ")
                    .append(course.getLate()).append(" tardanzas).\n");
        }
        if (shown == 0) {
            answer.append("Aún no hay registros de asistencia para tus cursos.");
        }
        return answer.toString().trim();
    }

    private String studentAccount() {
        try {
            DtoEstadoCuenta account = portalService.getStudentAccount();
            if (account == null) {
                return "No encontré movimientos de pago asociados a tu cuenta.";
            }
            StringBuilder answer = new StringBuilder("Estado de tu cuenta:\n")
                    .append("• Total pagado: S/ ").append(formatNumber(account.getTotalPaid())).append("\n")
                    .append("• Saldo pendiente: S/ ").append(formatNumber(account.getTotalPending())).append("\n")
                    .append("• Cuotas vencidas: ").append(account.getOverdueCount());
            if (account.getNextDueDate() != null) {
                answer.append("\n• Próximo vencimiento: ").append(formatDate(account.getNextDueDate()))
                        .append(account.getNextConcept() != null ? " · " + account.getNextConcept() : "");
            }
            return answer.toString();
        } catch (RuntimeException exception) {
            return "No pude consultar tu estado de cuenta en este momento. Revisa la pestaña Pagos del portal.";
        }
    }

    private String studentCourses(DtoPortalEstudiante student) {
        List<DtoPortalEstudiante.Curso> courses = student.getCourses();
        if (courses == null || courses.isEmpty()) {
            return "No tienes cursos matriculados en el periodo actual. Puedes revisar tu historial en Mi avance académico → Cursos.";
        }
        StringBuilder answer = new StringBuilder("Tus cursos del periodo ")
                .append(nullSafe(student.getPeriodCode(), "actual")).append(":\n");
        int shown = 0;
        for (DtoPortalEstudiante.Curso course : courses) {
            if (shown++ >= MAX_ITEMS) {
                answer.append("• … y ").append(courses.size() - MAX_ITEMS).append(" curso(s) más.\n");
                break;
            }
            answer.append("• ").append(course.getCourseCode()).append("-").append(course.getSectionCode())
                    .append(" · ").append(course.getCourseName())
                    .append(" (").append(course.getCredits()).append(" créditos)");
            if (course.getTeacherName() != null) {
                answer.append(" · Docente: ").append(course.getTeacherName());
            }
            if (course.getSchedule() != null && !course.getSchedule().isBlank()) {
                answer.append(" · ").append(course.getSchedule());
            }
            answer.append(".\n");
        }
        return answer.toString().trim();
    }

    // ---------------------------------------------------------------------
    // Docente
    // ---------------------------------------------------------------------
    private Optional<DtoRespuestaAsistente> teacherAnswer(String question) {
        DtoPortalDocente teacher;
        try {
            teacher = portalService.getTeacherSummary();
        } catch (RuntimeException exception) {
            return Optional.of(contextAnswer(
                    "No encontré una ficha docente vinculada a tu cuenta. Contacta a la administración.",
                    "Ficha docente", "La cuenta no tiene docente asociado."));
        }
        if (teacher == null) {
            return Optional.empty();
        }

        if (hasAny(question, "pendiente", "entrega", "calificar", "corregir")) {
            return Optional.of(contextAnswer(teacherPending(teacher), "Pendientes docentes", "Entregas y justificaciones por atender."));
        }
        if (hasAny(question, "justificacion", "falta", "asistencia")) {
            return Optional.of(contextAnswer(teacherJustifications(teacher), "Justificaciones", "Solicitudes de asistencia pendientes."));
        }
        if (hasAny(question, "acta", "cerrar", "cierre")) {
            return Optional.of(contextAnswer(teacherActs(teacher), "Actas académicas", "Estado de actas por sección."));
        }
        if (hasAny(question, "estudiante", "alumno", "matriculado")) {
            return Optional.of(contextAnswer(teacherStudents(teacher), "Estudiantes asignados", "Total de estudiantes en tus secciones."));
        }
        if (hasAny(question, "horario", "hoy", "clase", "aula")) {
            return Optional.of(contextAnswer(teacherSchedule(teacher), "Horario docente", "Clases y aulas asignadas."));
        }
        if (hasAny(question, "bandeja", "notificacion", "mensaje", "comunicado")) {
            return Optional.of(contextAnswer(
                    "Tus novedades están en Mis secciones → Novedades. Ahora se muestran en formato de bandeja compacta y con paginación; "
                            + "desde ahí puedes marcar notificaciones como leídas y abrir el detalle.",
                    "Bandeja docente", "Novedades y mensajes del portal docente."));
        }
        if (hasAny(question, "seccion", "carga", "curso", "materia")) {
            return Optional.of(contextAnswer(teacherSections(teacher), "Secciones asignadas", "Carga lectiva del docente."));
        }
        return Optional.empty();
    }

    private String teacherSections(DtoPortalDocente teacher) {
        List<DtoPortalDocente.Seccion> sections = teacher.getSections();
        if (sections == null || sections.isEmpty()) {
            return "No tienes secciones asignadas en este momento.";
        }
        StringBuilder answer = new StringBuilder("Tus secciones asignadas son ").append(sections.size()).append(":\n");
        int shown = 0;
        for (DtoPortalDocente.Seccion section : sections) {
            if (shown++ >= MAX_ITEMS) {
                answer.append("• … y ").append(sections.size() - MAX_ITEMS).append(" sección(es) más.\n");
                break;
            }
            answer.append("• ").append(section.getCourseCode()).append("-").append(section.getSectionCode())
                    .append(" · ").append(section.getCourseName())
                    .append(" (").append(section.getPeriodCode()).append(")")
                    .append(": ").append(section.getStudents()).append(" estudiantes, ")
                    .append(section.getEvaluations()).append(" evaluaciones, acta ")
                    .append("CERRADA".equalsIgnoreCase(section.getActaStatus()) ? "cerrada" : "abierta")
                    .append(".\n");
        }
        return answer.toString().trim();
    }

    private String teacherPending(DtoPortalDocente teacher) {
        long submissions = 0;
        long justifications = 0;
        StringJoiner detail = new StringJoiner("\n");
        for (DtoPortalDocente.Seccion section : teacher.getSections()) {
            submissions += section.getPendingSubmissions();
            justifications += section.getPendingJustifications();
            if (section.getPendingSubmissions() > 0 || section.getPendingJustifications() > 0) {
                detail.add("• " + section.getCourseCode() + "-" + section.getSectionCode()
                        + ": " + section.getPendingSubmissions() + " entrega(s) por calificar y "
                        + section.getPendingJustifications() + " justificación(es).");
            }
        }
        if (submissions + justifications == 0) {
            return "No tienes entregas ni justificaciones pendientes. Todo está al día.";
        }
        return "Tienes " + submissions + " entrega(s) por calificar y " + justifications
                + " justificación(es) pendientes.\n" + detail;
    }

    private String teacherJustifications(DtoPortalDocente teacher) {
        long pending = teacher.getSections().stream()
                .mapToLong(DtoPortalDocente.Seccion::getPendingJustifications).sum();
        if (pending == 0) {
            return "No tienes justificaciones de asistencia pendientes.";
        }
        return "Tienes " + pending + " justificación(es) de asistencia pendientes. "
                + "Puedes revisarlas en la sección correspondiente, pestaña Asistencia.";
    }

    private String teacherActs(DtoPortalDocente teacher) {
        long open = teacher.getSections().stream()
                .filter(section -> !"CERRADA".equalsIgnoreCase(section.getActaStatus())).count();
        long closed = teacher.getSections().size() - open;
        if (open == 0) {
            return "Todas tus actas están cerradas (" + closed + ").";
        }
        return "Tienes " + open + " acta(s) abierta(s) y " + closed + " cerrada(s). "
                + "Puedes revisar y cerrar cada acta desde la sección, pestaña Acta.";
    }

    private String teacherStudents(DtoPortalDocente teacher) {
        long total = teacher.getSections().stream().mapToLong(DtoPortalDocente.Seccion::getStudents).sum();
        return "Tienes " + total + " estudiante(s) matriculado(s) en tus "
                + teacher.getSections().size() + " sección(es).";
    }

    private String teacherSchedule(DtoPortalDocente teacher) {
        if (teacher.getSections().isEmpty()) {
            return "No tienes secciones ni horario asignado.";
        }
        StringBuilder answer = new StringBuilder("Horario de tus secciones:\n");
        int shown = 0;
        for (DtoPortalDocente.Seccion section : teacher.getSections()) {
            if (shown++ >= MAX_ITEMS) {
                answer.append("• … y más secciones.\n");
                break;
            }
            answer.append("• ").append(section.getCourseCode()).append("-").append(section.getSectionCode())
                    .append(": ").append(section.getSchedule() == null || section.getSchedule().isBlank()
                            ? "horario por definir" : section.getSchedule());
            if (section.getClassroom() != null && !section.getClassroom().isBlank()) {
                answer.append(" · Aula ").append(section.getClassroom());
            }
            answer.append(".\n");
        }
        return answer.toString().trim();
    }

    // ---------------------------------------------------------------------
    // Administrador
    // ---------------------------------------------------------------------
    private Optional<DtoRespuestaAsistente> adminAnswer(String question) {
        DtoResumenDashboard summary;
        try {
            summary = dashboardService.getSummary();
        } catch (RuntimeException exception) {
            return Optional.empty();
        }
        if (summary == null) {
            return Optional.empty();
        }

        if (hasAny(question, "faltan matricular", "falta matricular", "sin matricular",
                "no matriculados", "por matricular", "pendientes de matricula",
                "quienes faltan", "que alumnos faltan")) {
            return Optional.of(contextAnswer(studentsWithoutEnrollment(),
                    "Estudiantes sin matrícula", "Alumnos activos sin matrícula en el periodo vigente."));
        }
        if (hasAny(question, "matriculados", "matriculadas", "estudiantes matriculados",
                "alumnos matriculados", "quienes estan matriculados")) {
            return Optional.of(contextAnswer(enrolledStudents(),
                    "Estudiantes matriculados", "Alumnos con matrícula activa en el periodo."));
        }

        if (hasAny(question, "estudiante", "alumno") && hasAny(question, "docente", "profesor")) {
            var students = summary.getEstudiantes();
            var teachers = summary.getDocentes();
            return Optional.of(contextAnswer(
                    "La institución tiene " + (students == null ? 0 : students.getTotal())
                            + " estudiantes (" + (students == null ? 0 : students.getActivos()) + " activos) y "
                            + (teachers == null ? 0 : teachers.getTotal())
                            + " docentes (" + (teachers == null ? 0 : teachers.getActivos()) + " activos).",
                    "Estudiantes y docentes", "Totales del padrón y del claustro."));
        }
        if (hasAny(question, "periodo", "ciclo academico")) {
            DtoPeriodoDashboard period = summary.getPeriodo();
            if (period == null) {
                return Optional.of(contextAnswer("No hay un periodo académico configurado.", "Periodo académico", "Configuración institucional."));
            }
            return Optional.of(contextAnswer(
                    "Periodo vigente: " + nullSafe(period.getCodigo(), "sin código")
                            + (period.getFechaInicio() != null && period.getFechaFin() != null
                            ? " (" + formatDate(period.getFechaInicio()) + " al " + formatDate(period.getFechaFin()) + ")" : "")
                            + ".\n• Matrículas activas: " + period.getMatriculas()
                            + "\n• Secciones: " + period.getSecciones()
                            + "\n• Avance del periodo: " + (period.getAvance() == null ? "sin dato" : period.getAvance() + " %"),
                    "Periodo académico", "Fechas, matrículas y avance del periodo vigente."));
        }
        if (hasAny(question, "solicitud", "tramite") && hasAny(question, "pendiente", "por aprobar", "por resolver")) {
            long academic = studentRequestRepository.countByStatusAndActiveTrue("PENDIENTE");
            long teacher = teacherRequestRepository.findByStatusAndActiveTrueOrderByCreatedAtAsc("PENDIENTE").size();
            return Optional.of(contextAnswer(
                    "Solicitudes pendientes:\n• Estudiantes: " + academic
                            + "\n• Docentes (cambios de nota, actas): " + teacher
                            + "\n\nPuedes gestionarlas desde Solicitudes Académicas y Aprobaciones Docentes.",
                    "Bandejas de aprobación", "Solicitudes pendientes de estudiantes y docentes."));
        }
        if (hasAny(question, "aprobacion", "solicitud docente", "cambio de nota")) {
            long teacher = teacherRequestRepository.findByStatusAndActiveTrueOrderByCreatedAtAsc("PENDIENTE").size();
            return Optional.of(contextAnswer(
                    "Hay " + teacher + " solicitud(es) docente(s) pendientes de aprobación. "
                            + "Incluyen cambios de nota, rectificaciones y cierres de acta; revísalas en Aprobaciones Docentes.",
                    "Aprobaciones docentes", "Solicitudes docentes pendientes."));
        }
        if (hasAny(question, "matricula", "matriculado", "matriculas")) {
            return Optional.of(contextAnswer(enrollmentSummary(summary),
                    "Matrículas", "Matrículas y estudiantes del periodo vigente."));
        }
        if (hasAny(question, "facultad") && hasAny(question, "carrera")) {
            return Optional.of(contextAnswer(
                    "La institución tiene " + facultyRepository.countByActiveTrue() + " facultades y "
                            + careerRepository.countByActiveTrue() + " carreras activas.\n"
                            + breakdown(summary.getEstudiantesPorFacultad(), "Estudiantes por facultad", 6)
                            + "\n" + breakdown(summary.getEstudiantesPorCarrera(), "Estudiantes por carrera", 8),
                    "Facultades y carreras", "Catálogos y distribución de estudiantes."));
        }
        if (hasAny(question, "facultad")) {
            return Optional.of(contextAnswer(facultySummary(summary),
                    "Facultades", "Facultades y distribución de estudiantes."));
        }
        if (hasAny(question, "carrera")) {
            return Optional.of(contextAnswer(careerSummary(summary),
                    "Carreras", "Carreras y distribución de estudiantes."));
        }
        if (hasAny(question, "curso", "malla")) {
            return Optional.of(contextAnswer(courseSummary(),
                    "Cursos y mallas", "Cursos activos y planes de estudio."));
        }
        if (hasAny(question, "docente", "profesor", "claustro")) {
            return Optional.of(contextAnswer(teacherSummary(summary),
                    "Claustro docente", "Docentes por facultad y especialidad."));
        }
        if (hasAny(question, "estudiante", "alumno", "padron")) {
            return Optional.of(contextAnswer(studentSummary(summary),
                    "Padrón estudiantil", "Estudiantes por carrera y ciclo."));
        }
        if (hasAny(question, "usuario", "cuenta", "rol")) {
            var users = summary.getUsuarios();
            return Optional.of(contextAnswer(
                    "Usuarios del sistema: " + (users == null ? 0 : users.getTotal())
                            + " (activos: " + (users == null ? 0 : users.getActivos()) + "). "
                            + "Los roles disponibles son Universidad, Docente y Estudiante.",
                    "Usuarios y roles", "Cuentas y roles del sistema."));
        }
        if (hasAny(question, "resumen", "estadistica", "cuantos", "totales", "dashboard",
                "base de datos", "que tienes", "que informacion")) {
            return Optional.of(contextAnswer(fullSummary(summary),
                    "Resumen institucional", "Totales generales y distribución del sistema."));
        }
        return Optional.empty();
    }

    // ---------------------------------------------------------------------
    // Consultas institucionales
    // ---------------------------------------------------------------------
    private String studentsWithoutEnrollment() {
        PeriodoAcademico period = currentPeriod();
        if (period == null) {
            return "No hay un periodo académico vigente configurado.";
        }
        List<Estudiante> missing = studentRepository.findActiveWithoutEnrollmentInPeriod(period.getId());
        long enrolled = enrollmentRepository.countDistinctActiveStudentsByPeriod(period.getId());
        long total = studentRepository.countByActiveTrue();
        if (missing.isEmpty()) {
            return "Todos los estudiantes activos (" + total + ") tienen matrícula en el periodo "
                    + period.getCode() + ".";
        }
        StringBuilder answer = new StringBuilder()
                .append("Periodo ").append(period.getCode()).append(": ")
                .append(enrolled).append(" de ").append(total)
                .append(" estudiantes activos tienen matrícula.\n")
                .append("Faltan matricular ").append(missing.size()).append(":\n");
        int shown = 0;
        for (Estudiante student : missing) {
            if (shown++ >= 12) {
                answer.append("• … y ").append(missing.size() - 12).append(" estudiante(s) más.\n");
                break;
            }
            answer.append("• ").append(student.getCode()).append(" · ")
                    .append(student.getFirstName()).append(" ").append(student.getLastName())
                    .append(" · ").append(student.getCareer() == null ? "sin carrera" : student.getCareer().getName())
                    .append(" · ciclo ").append(student.getCurrentCycle()).append("\n");
        }
        answer.append("\nPuedes matricularlos desde Estructura Académica → Matrículas.");
        return answer.toString().trim();
    }

    private String enrolledStudents() {
        PeriodoAcademico period = currentPeriod();
        if (period == null) {
            return "No hay un periodo académico vigente configurado.";
        }
        List<Estudiante> enrolled = enrollmentRepository.findActiveStudentsByPeriod(period.getId());
        long enrollments = enrollmentRepository.countActiveByPeriodId(period.getId());
        if (enrolled.isEmpty()) {
            return "No hay estudiantes con matrícula activa en el periodo " + period.getCode() + ".";
        }
        StringBuilder answer = new StringBuilder()
                .append("Periodo ").append(period.getCode()).append(": ")
                .append(enrolled.size()).append(" estudiante(s) con matrícula activa y ")
                .append(enrollments).append(" matrícula(s) por curso.\n");
        int shown = 0;
        for (Estudiante student : enrolled) {
            if (shown++ >= 12) {
                answer.append("• … y ").append(enrolled.size() - 12).append(" estudiante(s) más.\n");
                break;
            }
            answer.append("• ").append(student.getCode()).append(" · ")
                    .append(student.getFirstName()).append(" ").append(student.getLastName())
                    .append(" · ").append(student.getCareer() == null ? "sin carrera" : student.getCareer().getName())
                    .append("\n");
        }
        return answer.toString().trim();
    }

    private String enrollmentSummary(DtoResumenDashboard summary) {
        PeriodoAcademico period = currentPeriod();
        DtoPeriodoDashboard dashboardPeriod = summary.getPeriodo();
        long active = period == null
                ? (dashboardPeriod == null || dashboardPeriod.getMatriculas() == null ? 0 : dashboardPeriod.getMatriculas())
                : enrollmentRepository.countActiveByPeriodId(period.getId());
        long students = period == null ? 0 : enrollmentRepository.countDistinctActiveStudentsByPeriod(period.getId());
        long totalStudents = studentRepository.countByActiveTrue();
        return "Periodo vigente: " + (period == null ? "sin periodo" : period.getCode()) + ".\n"
                + "• Matrículas activas por curso: " + active + "\n"
                + "• Estudiantes con matrícula: " + students + " de " + totalStudents + " activos\n"
                + "• Secciones del periodo: " + (dashboardPeriod == null ? 0 : dashboardPeriod.getSecciones()) + "\n\n"
                + "Puedes preguntarme «¿Qué alumnos faltan matricular?» para ver el detalle.";
    }

    private String facultySummary(DtoResumenDashboard summary) {
        return "Facultades activas: " + facultyRepository.countByActiveTrue() + ".\n"
                + breakdown(summary.getEstudiantesPorFacultad(), "Estudiantes por facultad", 8);
    }

    private String careerSummary(DtoResumenDashboard summary) {
        return "Carreras activas: " + careerRepository.countByActiveTrue() + ".\n"
                + breakdown(summary.getEstudiantesPorCarrera(), "Estudiantes por carrera", 10);
    }

    private String courseSummary() {
        List<com.gestoracad.entity.Curso> courses = courseRepository.findAllByOrderByCodeAsc()
                .stream().filter(com.gestoracad.entity.Curso::isActive).toList();
        StringBuilder answer = new StringBuilder("Cursos activos: ").append(courses.size()).append(".\n");
        if (!courses.isEmpty()) {
            answer.append("Ejemplos del catálogo:\n");
            courses.stream().limit(10).forEach(course ->
                    answer.append("• ").append(course.getCode()).append(" · ")
                            .append(course.getName()).append(" (").append(course.getCredits()).append(" créditos)\n"));
        }
        answer.append("\nCada carrera tiene su plan de estudios con la malla correspondiente.");
        return answer.toString();
    }

    private String teacherSummary(DtoResumenDashboard summary) {
        var teachers = summary.getDocentes();
        StringBuilder answer = new StringBuilder()
                .append("Docentes registrados: ").append(teachers == null ? 0 : teachers.getTotal())
                .append(" (activos: ").append(teachers == null ? 0 : teachers.getActivos()).append(").\n");
        answer.append(breakdown(summary.getDocentesPorFacultad(), "Docentes por facultad", 6));
        List<Docente> list = teacherRepository.findAllByOrderByLastNameAscFirstNameAsc()
                .stream().filter(Docente::isActive).limit(8).toList();
        if (!list.isEmpty()) {
            answer.append("\nAlgunos docentes:\n");
            for (Docente teacher : list) {
                answer.append("• ").append(teacher.getFirstName()).append(" ").append(teacher.getLastName())
                        .append(" · ").append(teacher.getFaculty() == null ? "sin facultad" : teacher.getFaculty().getName())
                        .append(teacher.getMainSpecialty() == null ? "" : " · " + teacher.getMainSpecialty())
                        .append("\n");
            }
        }
        return answer.toString().trim();
    }

    private String studentSummary(DtoResumenDashboard summary) {
        var students = summary.getEstudiantes();
        return "Estudiantes registrados: " + (students == null ? 0 : students.getTotal())
                + " (activos: " + (students == null ? 0 : students.getActivos()) + ").\n"
                + breakdown(summary.getEstudiantesPorCarrera(), "Estudiantes por carrera", 8)
                + "\n" + breakdown(summary.getEstudiantesPorCiclo(), "Estudiantes por ciclo", 6);
    }

    private String fullSummary(DtoResumenDashboard summary) {
        var students = summary.getEstudiantes();
        var teachers = summary.getDocentes();
        var users = summary.getUsuarios();
        return "Resumen institucional:\n"
                + "• Estudiantes: " + (students == null ? 0 : students.getTotal())
                + " (" + (students == null ? 0 : students.getActivos()) + " activos)\n"
                + "• Docentes: " + (teachers == null ? 0 : teachers.getTotal())
                + " (" + (teachers == null ? 0 : teachers.getActivos()) + " activos)\n"
                + "• Usuarios: " + (users == null ? 0 : users.getTotal()) + "\n"
                + "• Facultades: " + facultyRepository.countByActiveTrue() + "\n"
                + "• Carreras: " + careerRepository.countByActiveTrue() + "\n"
                + "• Cursos activos: " + courseRepository.countByActiveTrue() + "\n"
                + breakdown(summary.getEstudiantesPorCarrera(), "Estudiantes por carrera", 7);
    }

    private String breakdown(List<DtoConteoDashboard> items, String title, int max) {
        if (items == null || items.isEmpty()) {
            return title + ": sin datos.";
        }
        StringBuilder answer = new StringBuilder(title + ":\n");
        int shown = 0;
        for (DtoConteoDashboard item : items) {
            if (shown++ >= max) {
                answer.append("• …\n");
                break;
            }
            answer.append("• ").append(item.getEtiqueta()).append(": ").append(item.getTotal()).append("\n");
        }
        return answer.toString().trim();
    }

    private PeriodoAcademico currentPeriod() {
        return periodRepository.findFirstByCurrentTrueAndActiveTrue().orElse(null);
    }

    // ---------------------------------------------------------------------
    // Contexto para GPT
    // ---------------------------------------------------------------------
    private String studentContext(DtoPortalEstudiante student) {
        if (student == null) {
            return null;
        }
        StringBuilder context = new StringBuilder("PORTAL: ESTUDIANTE\n")
                .append("Nombre: ").append(student.getFirstName()).append(" ").append(student.getLastName()).append("\n")
                .append("Código: ").append(student.getCode()).append("\n")
                .append("Carrera: ").append(nullSafe(student.getCareer(), "sin carrera")).append("\n")
                .append("Ciclo: ").append(student.getCurrentCycle()).append("\n")
                .append("Promedio ponderado: ").append(formatNumber(student.getWeightedAverage())).append("\n")
                .append("Créditos aprobados: ").append(student.getApprovedCredits()).append("\n")
                .append("Periodo: ").append(nullSafe(student.getPeriodCode(), "sin periodo")).append("\n");
        if (student.getPlan() != null) {
            context.append("Plan: ").append(student.getPlan().getName())
                    .append(" (").append(student.getPlan().getProgressPercent()).append(" % de avance)\n");
        }
        context.append("Cursos:\n");
        for (DtoPortalEstudiante.Curso course : student.getCourses()) {
            context.append("- ").append(course.getCourseCode()).append("-").append(course.getSectionCode())
                    .append(" ").append(course.getCourseName())
                    .append(", promedio ").append(course.getAverage() == null ? "sin nota" : formatNumber(course.getAverage()))
                    .append(", asistencia ").append(course.getPresent()).append("/")
                    .append(course.getPresent() + course.getAbsent() + course.getLate()).append("\n");
        }
        return context.toString();
    }

    private String teacherContext(DtoPortalDocente teacher) {
        if (teacher == null) {
            return null;
        }
        StringBuilder context = new StringBuilder("PORTAL: DOCENTE\n")
                .append("Nombre: ").append(teacher.getName()).append("\n")
                .append("Código: ").append(teacher.getCode()).append("\n")
                .append("Facultad: ").append(nullSafe(teacher.getFaculty(), "sin facultad")).append("\n")
                .append("Secciones:\n");
        for (DtoPortalDocente.Seccion section : teacher.getSections()) {
            context.append("- ").append(section.getCourseCode()).append("-").append(section.getSectionCode())
                    .append(" ").append(section.getCourseName())
                    .append(", ").append(section.getStudents()).append(" estudiantes")
                    .append(", acta ").append(section.getActaStatus())
                    .append(", entregas pendientes ").append(section.getPendingSubmissions())
                    .append(", justificaciones pendientes ").append(section.getPendingJustifications())
                    .append("\n");
        }
        return context.toString();
    }

    private String adminContext() {
        DtoResumenDashboard summary = dashboardService.getSummary();
        if (summary == null) {
            return null;
        }
        long academic = studentRequestRepository.countByStatusAndActiveTrue("PENDIENTE");
        long teacher = teacherRequestRepository.findByStatusAndActiveTrueOrderByCreatedAtAsc("PENDIENTE").size();
        DtoPeriodoDashboard period = summary.getPeriodo();
        return "PORTAL: ADMINISTRADOR\n"
                + "Usuario: " + UtilidadesSeguridad.getCurrentUsername() + "\n"
                + "Estudiantes: " + (summary.getEstudiantes() == null ? 0 : summary.getEstudiantes().getTotal()) + "\n"
                + "Docentes: " + (summary.getDocentes() == null ? 0 : summary.getDocentes().getTotal()) + "\n"
                + "Facultades: " + safeNumber(summary.getFacultades()) + "\n"
                + "Carreras: " + safeNumber(summary.getCarreras()) + "\n"
                + "Cursos activos: " + courseRepository.countByActiveTrue() + "\n"
                + "Periodo: " + (period == null ? "sin periodo" : period.getCodigo())
                + ", matrículas activas: " + (period == null ? 0 : period.getMatriculas()) + "\n"
                + "Solicitudes de estudiantes pendientes: " + academic + "\n"
                + "Solicitudes docentes pendientes: " + teacher + "\n";
    }

    // ---------------------------------------------------------------------
    // Utilidades
    // ---------------------------------------------------------------------
    private DtoRespuestaAsistente welcomeMessage() {
        String role;
        String capabilities;
        String examples;
        if (UtilidadesSeguridad.hasAuthority("ROLE_ESTUDIANTE")) {
            role = "portal del estudiante";
            capabilities = "tus cursos matriculados, notas, promedio, asistencia, avance curricular, pagos, solicitudes y bandeja";
            examples = "«¿Cuál es mi promedio?» o «¿Qué cursos tengo?»";
        } else if (UtilidadesSeguridad.hasAuthority("ROLE_DOCENTE")) {
            role = "portal docente";
            capabilities = "tus secciones, estudiantes, entregas por calificar, justificaciones, actas, horarios y novedades";
            examples = "«¿Qué pendientes tengo?» o «¿Cuáles son mis secciones?»";
        } else if (UtilidadesSeguridad.hasAuthority("ROLE_UNIVERSIDAD")) {
            role = "panel institucional";
            capabilities = "totales de estudiantes y docentes, facultades, carreras, cursos y mallas, matrículas, periodo vigente y solicitudes pendientes";
            examples = "«¿Cuántos estudiantes hay?» o «¿Qué solicitudes están pendientes?»";
        } else {
            role = "Gestor Académico Virtual";
            capabilities = "matrícula, cursos, actas, periodos, portales, roles y permisos";
            examples = "«¿Cómo se registra una matrícula?» o «¿Qué roles existen?»";
        }
        return contextAnswer(
                "Hola, " + UtilidadesSeguridad.getCurrentUsername() + ". Estás en el " + role + ".\n"
                        + "Puedo ayudarte con " + capabilities + ".\n\n"
                        + "Prueba una pregunta como: " + examples + ".",
                "Asistente del portal",
                "Respuesta adaptada al rol del usuario.");
    }

    private DtoRespuestaAsistente contextAnswer(String answer, String sourceName, String snippet) {
        DtoRespuestaAsistente response = new DtoRespuestaAsistente();
        response.setAnswer(answer);
        response.setMode("CONTEXTO");
        DtoRespuestaAsistente.Fuente source = new DtoRespuestaAsistente.Fuente();
        source.setName(sourceName);
        source.setCategory("PORTAL");
        source.setSnippet(snippet);
        source.setScore(1);
        response.setSources(List.of(source));
        return response;
    }

    private boolean isGreeting(String normalized) {
        return normalized.length() <= 45 && hasAny(normalized,
                "hola", "buenas", "buenos dias", "buenas tardes", "buenas noches", "hey",
                "quien eres", "que puedes hacer", "que sabes hacer", "ayuda", "auxilio");
    }

    private boolean isCapabilitiesQuestion(String normalized) {
        return hasAny(normalized,
                "que puedes hacer", "que sabes hacer", "para que sirves", "como funciona",
                "que informacion tienes", "en que me ayudas", "opciones");
    }

    private boolean hasAny(String text, String... terms) {
        for (String term : terms) {
            if (text.contains(term)) {
                return true;
            }
        }
        return false;
    }

    private String normalize(String value) {
        if (value == null) {
            return "";
        }
        return Normalizer.normalize(value.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private String formatNumber(BigDecimal value) {
        return value == null ? "sin dato" : String.format(Locale.ROOT, "%.2f", value);
    }

    private String formatDate(LocalDate value) {
        return value == null ? "sin fecha" : DATE_FORMAT.format(value);
    }

    private String nullSafe(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private long safeNumber(Long value) {
        return value == null ? 0 : value;
    }
}
