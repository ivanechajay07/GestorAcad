package com.gestoracad.service.impl;

import com.gestoracad.dto.DtoActaPreview;
import com.gestoracad.dto.DtoComunicado;
import com.gestoracad.dto.DtoEntregaRequest;
import com.gestoracad.dto.DtoEntregaTarea;
import com.gestoracad.dto.DtoEstadoCuenta;
import com.gestoracad.dto.DtoTrabajoCurso;
import com.gestoracad.dto.DtoTarea;
import com.gestoracad.dto.DtoPortalDocente;
import com.gestoracad.dto.DtoPortalEstudiante;
import com.gestoracad.dto.DtoAsistenciaEstudiante;
import com.gestoracad.dto.DtoJustificacionAsistencia;
import com.gestoracad.dto.DtoSolicitudJustificacion;
import com.gestoracad.audit.AccionAuditoria;
import com.gestoracad.entity.Acta;
import com.gestoracad.entity.ActaDetalle;
import com.gestoracad.entity.Asistencia;
import com.gestoracad.entity.Calificacion;
import com.gestoracad.entity.Comunicado;
import com.gestoracad.entity.ComunicadoLectura;
import com.gestoracad.entity.Docente;
import com.gestoracad.entity.EntregaTarea;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.Evaluacion;
import com.gestoracad.entity.HorarioSeccion;
import com.gestoracad.entity.JustificacionAsistencia;
import com.gestoracad.entity.MaterialCurso;
import com.gestoracad.entity.Matricula;
import com.gestoracad.entity.ParametroSistema;
import com.gestoracad.entity.PagoEstudiante;
import com.gestoracad.entity.PlanCurso;
import com.gestoracad.entity.PlanEstudio;
import com.gestoracad.entity.Seccion;
import com.gestoracad.entity.TareaCurso;
import com.gestoracad.entity.Usuario;
import com.gestoracad.exception.ExcepcionApi;
import com.gestoracad.exception.ExcepcionRecursoNoEncontrado;
import com.gestoracad.mapper.MapeadorComunicado;
import com.gestoracad.mapper.MapeadorEntregaTarea;
import com.gestoracad.mapper.MapeadorJustificacionAsistencia;
import com.gestoracad.mapper.MapeadorMaterialCurso;
import com.gestoracad.mapper.MapeadorPagoEstudiante;
import com.gestoracad.mapper.MapeadorTareaCurso;
import com.gestoracad.repository.RepositorioActa;
import com.gestoracad.repository.RepositorioActaDetalle;
import com.gestoracad.repository.RepositorioAsistencia;
import com.gestoracad.repository.RepositorioCalificacion;
import com.gestoracad.repository.RepositorioComunicado;
import com.gestoracad.repository.RepositorioComunicadoLectura;
import com.gestoracad.repository.RepositorioDocente;
import com.gestoracad.repository.RepositorioEntregaTarea;
import com.gestoracad.repository.RepositorioEstudiante;
import com.gestoracad.repository.RepositorioEvaluacion;
import com.gestoracad.repository.RepositorioHorarioSeccion;
import com.gestoracad.repository.RepositorioJustificacionAsistencia;
import com.gestoracad.repository.RepositorioMaterialCurso;
import com.gestoracad.repository.RepositorioMatricula;
import com.gestoracad.repository.RepositorioParametroSistema;
import com.gestoracad.repository.RepositorioPagoEstudiante;
import com.gestoracad.repository.RepositorioPeriodoAcademico;
import com.gestoracad.repository.RepositorioPlanCurso;
import com.gestoracad.repository.RepositorioPlanEstudio;
import com.gestoracad.repository.RepositorioSeccion;
import com.gestoracad.repository.RepositorioTareaCurso;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.security.UtilidadesSeguridad;
import com.gestoracad.service.ServicioArchivos;
import com.gestoracad.service.ServicioAuditoria;
import com.gestoracad.service.ServicioNotificacion;
import com.gestoracad.service.ServicioPortalAcademico;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Implementación de los portales de estudiante y docente.
 * Todas las consultas se acotan por la cuenta autenticada.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Service
public class ServicioPortalAcademicoImpl implements ServicioPortalAcademico {

    private static final String PARAM_MIN_GRADE = "NOTA_MINIMA_APROBATORIA";
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal TWENTY = new BigDecimal("20");

    private final RepositorioUsuario userRepository;
    private final RepositorioEstudiante studentRepository;
    private final RepositorioDocente teacherRepository;
    private final RepositorioMatricula enrollmentRepository;
    private final RepositorioSeccion sectionRepository;
    private final RepositorioEvaluacion evaluationRepository;
    private final RepositorioCalificacion gradeRepository;
    private final RepositorioAsistencia attendanceRepository;
    private final RepositorioActa actaRepository;
    private final RepositorioActaDetalle actaDetailRepository;
    private final RepositorioHorarioSeccion scheduleRepository;
    private final RepositorioParametroSistema parameterRepository;
    private final RepositorioPeriodoAcademico periodRepository;
    private final RepositorioPlanEstudio planRepository;
    private final RepositorioPlanCurso planCourseRepository;
    private final RepositorioJustificacionAsistencia justificationRepository;
    private final MapeadorJustificacionAsistencia justificationMapper;
    private final RepositorioComunicado announcementRepository;
    private final RepositorioComunicadoLectura announcementReadRepository;
    private final MapeadorComunicado announcementMapper;
    private final RepositorioMaterialCurso materialRepository;
    private final RepositorioTareaCurso taskRepository;
    private final RepositorioEntregaTarea submissionRepository;
    private final MapeadorMaterialCurso materialMapper;
    private final MapeadorTareaCurso taskMapper;
    private final MapeadorEntregaTarea submissionMapper;
    private final RepositorioPagoEstudiante paymentRepository;
    private final MapeadorPagoEstudiante paymentMapper;
    private final ServicioArchivos fileService;
    private final ServicioAuditoria auditService;
    private final ServicioNotificacion notificationService;

    public ServicioPortalAcademicoImpl(RepositorioUsuario userRepository,
                                       RepositorioEstudiante studentRepository,
                                       RepositorioDocente teacherRepository,
                                       RepositorioMatricula enrollmentRepository,
                                       RepositorioSeccion sectionRepository,
                                       RepositorioEvaluacion evaluationRepository,
                                       RepositorioCalificacion gradeRepository,
                                       RepositorioAsistencia attendanceRepository,
                                       RepositorioActa actaRepository,
                                       RepositorioActaDetalle actaDetailRepository,
                                       RepositorioHorarioSeccion scheduleRepository,
                                       RepositorioParametroSistema parameterRepository,
                                       RepositorioPeriodoAcademico periodRepository,
                                       RepositorioPlanEstudio planRepository,
                                       RepositorioPlanCurso planCourseRepository,
                                       RepositorioJustificacionAsistencia justificationRepository,
                                       MapeadorJustificacionAsistencia justificationMapper,
                                       RepositorioComunicado announcementRepository,
                                       RepositorioComunicadoLectura announcementReadRepository,
                                       MapeadorComunicado announcementMapper,
                                       RepositorioMaterialCurso materialRepository,
                                       RepositorioTareaCurso taskRepository,
                                       RepositorioEntregaTarea submissionRepository,
                                       MapeadorMaterialCurso materialMapper,
                                       MapeadorTareaCurso taskMapper,
                                       MapeadorEntregaTarea submissionMapper,
                                       RepositorioPagoEstudiante paymentRepository,
                                       MapeadorPagoEstudiante paymentMapper,
                                       ServicioArchivos fileService,
                                       ServicioAuditoria auditService,
                                       ServicioNotificacion notificationService) {
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.sectionRepository = sectionRepository;
        this.evaluationRepository = evaluationRepository;
        this.gradeRepository = gradeRepository;
        this.attendanceRepository = attendanceRepository;
        this.actaRepository = actaRepository;
        this.actaDetailRepository = actaDetailRepository;
        this.scheduleRepository = scheduleRepository;
        this.parameterRepository = parameterRepository;
        this.periodRepository = periodRepository;
        this.planRepository = planRepository;
        this.planCourseRepository = planCourseRepository;
        this.justificationRepository = justificationRepository;
        this.justificationMapper = justificationMapper;
        this.announcementRepository = announcementRepository;
        this.announcementReadRepository = announcementReadRepository;
        this.announcementMapper = announcementMapper;
        this.materialRepository = materialRepository;
        this.taskRepository = taskRepository;
        this.submissionRepository = submissionRepository;
        this.materialMapper = materialMapper;
        this.taskMapper = taskMapper;
        this.submissionMapper = submissionMapper;
        this.paymentRepository = paymentRepository;
        this.paymentMapper = paymentMapper;
        this.fileService = fileService;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    @Override
    @Transactional(readOnly = true)
    public DtoPortalEstudiante getStudentSummary() {
        Estudiante student = currentStudent();

        DtoPortalEstudiante summary = new DtoPortalEstudiante();
        summary.setCode(student.getCode());
        summary.setFirstName(student.getFirstName());
        summary.setLastName(student.getLastName());
        summary.setCareer(student.getCareer() == null ? null : student.getCareer().getName());
        summary.setFaculty(student.getFaculty() == null ? null : student.getFaculty().getName());
        summary.setCurrentCycle(student.getCurrentCycle());
        summary.setApprovedCredits(student.getApprovedCredits());
        summary.setWeightedAverage(student.getWeightedAverage());
        summary.setCondition(student.getCondition());
        summary.setMinimumGrade(minimumGrade());

        periodRepository.findFirstByCurrentTrueAndActiveTrue().ifPresent(period -> {
            summary.setPeriodCode(period.getCode());
            summary.setPeriodStart(period.getStartDate());
            summary.setPeriodEnd(period.getEndDate());
            summary.setEnrollmentStart(period.getEnrollmentStart());
            summary.setEnrollmentEnd(period.getEnrollmentEnd());
        });

        for (Matricula enrollment : enrollmentRepository.findActiveByStudentId(student.getId())) {
            if (summary.getPeriodCode() != null
                    && enrollment.getSection().getPeriod() != null
                    && !summary.getPeriodCode().equals(enrollment.getSection().getPeriod().getCode())) {
                continue;
            }
            summary.getCourses().add(buildCourse(enrollment, student));
        }
        if (summary.getPeriodCode() == null && !summary.getCourses().isEmpty()) {
            summary.setPeriodCode(summary.getCourses().get(0).getPeriodCode());
        }
        DtoPortalEstudiante.Plan plan = buildPlan(student, summary.getCourses());
        summary.setPlan(plan);
        if (plan != null) {
            // La malla y el encabezado deben mostrar el mismo avance académico.
            summary.setApprovedCredits(plan.getApprovedCredits());
        }
        return summary;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoPortalEstudiante.Curso> getStudentHistory() {
        Estudiante student = currentStudent();
        return enrollmentRepository.findAllByStudentIdDetailed(student.getId())
                .stream()
                .map(enrollment -> buildCourse(enrollment, student))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoAsistenciaEstudiante> getStudentAttendance(Long sectionId) {
        Estudiante student = currentStudent();

        boolean enrolled = enrollmentRepository.findAllByStudentIdDetailed(student.getId())
                .stream()
                .anyMatch(enrollment -> enrollment.getSection().getId().equals(sectionId));
        if (!enrolled) {
            throw new ExcepcionRecursoNoEncontrado("Sección", "id", sectionId);
        }

        return attendanceRepository
                .findBySectionIdAndStudentIdAndActiveTrueOrderByDateDesc(sectionId, student.getId())
                .stream()
                .map(attendance -> {
                    DtoAsistenciaEstudiante item = new DtoAsistenciaEstudiante();
                    item.setId(attendance.getId());
                    item.setDate(attendance.getDate());
                    item.setStatus(attendance.getStatus());
                    item.setObservation(attendance.getObservation());
                    JustificacionAsistencia justification = justificationRepository
                            .findByAttendanceIdAndActiveTrue(attendance.getId())
                            .orElse(null);
                    if (justification != null) {
                        item.setJustificationId(justification.getId());
                        item.setJustificationStatus(justification.getStatus());
                        item.setJustificationReason(justification.getReason());
                        item.setJustificationResponse(justification.getResponse());
                        item.setJustificationAttachmentName(justification.getAttachmentName());
                        item.setJustificationAttachmentSize(justification.getAttachmentSize());
                    }
                    boolean justifiableStatus = "AUSENTE".equals(attendance.getStatus())
                            || "TARDANZA".equals(attendance.getStatus());
                    item.setCanJustify(justifiableStatus && justification == null);
                    return item;
                })
                .toList();
    }

    @Override
    @Transactional
    public DtoJustificacionAsistencia requestAttendanceJustification(Long attendanceId,
                                                                     DtoSolicitudJustificacion dto,
                                                                     MultipartFile file,
                                                                     String clientIp, String userAgent) {
        Usuario user = currentUser();
        Estudiante student = currentStudent();

        Asistencia attendance = attendanceRepository.findById(attendanceId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Asistencia", "id", attendanceId));
        if (!attendance.getStudent().getId().equals(student.getId())) {
            throw new ExcepcionApi("No puedes justificar la asistencia de otro estudiante",
                    HttpStatus.FORBIDDEN);
        }
        if (!"AUSENTE".equals(attendance.getStatus()) && !"TARDANZA".equals(attendance.getStatus())) {
            throw new ExcepcionApi("Solo se pueden justificar ausencias o tardanzas");
        }
        if (justificationRepository.findByAttendanceIdAndActiveTrue(attendanceId).isPresent()) {
            throw new ExcepcionApi("Ya existe una justificación para este registro de asistencia");
        }

        JustificacionAsistencia entity = new JustificacionAsistencia();
        entity.setAttendance(attendance);
        entity.setStudent(student);
        entity.setSection(attendance.getSection());
        entity.setReason(dto.getReason().trim());
        entity.setStatus("PENDIENTE");
        entity.setActive(true);
        ServicioArchivos.ArchivoGuardado attachment = fileService.guardar(file, "justificaciones");
        if (attachment != null) {
            entity.setAttachmentName(attachment.originalName());
            entity.setAttachmentPath(attachment.storedPath());
            entity.setAttachmentType(attachment.contentType());
            entity.setAttachmentSize(attachment.size());
        }
        JustificacionAsistencia saved = justificationRepository.save(entity);

        auditService.log(user.getUsername(), AccionAuditoria.CREATE, "ASISTENCIA",
                "Justificación enviada para la asistencia " + attendanceId,
                "/api/v1/portal/student/attendance/" + attendanceId + "/justification",
                "POST", clientIp, "SUCCESS", userAgent,
                "tb_justificaciones_asistencia", saved.getId());

        String studentName = (student.getFirstName() + " " + student.getLastName()).trim();
        notificationService.notificarDocente(
                attendance.getSection().getTeacher(),
                "JUSTIFICACION",
                "Nueva justificación de asistencia",
                studentName + " · " + attendance.getDate(),
                "/my-sections/" + attendance.getSection().getId() + "?tab=attendance");

        return justificationMapper.toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoComunicado> getStudentAnnouncements() {
        Estudiante student = currentStudent();

        List<Long> sectionIds = currentSectionIds(student.getId());
        if (sectionIds.isEmpty()) {
            return List.of();
        }

        List<Comunicado> announcements = announcementRepository
                .findBySectionIdInAndActiveTrueOrderByPublishedAtDesc(sectionIds);
        if (announcements.isEmpty()) {
            return List.of();
        }

        Map<Long, LocalDateTime> reads = new HashMap<>();
        announcementReadRepository.findByStudentIdAndAnnouncementIdInAndActiveTrue(
                        student.getId(),
                        announcements.stream().map(Comunicado::getId).toList())
                .forEach(read -> reads.put(read.getAnnouncement().getId(), read.getReadAt()));

        return announcements.stream()
                .map(announcement -> {
                    DtoComunicado dto = announcementMapper.toDto(announcement);
                    dto.setRead(reads.containsKey(announcement.getId()));
                    dto.setReadAt(reads.get(announcement.getId()));
                    return dto;
                })
                .toList();
    }

    @Override
    @Transactional
    public DtoComunicado markAnnouncementRead(Long announcementId) {
        Estudiante student = currentStudent();

        Comunicado announcement = announcementRepository.findById(announcementId)
                .filter(Comunicado::isActive)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado(
                        "Comunicado", "id", announcementId));

        boolean enrolled = enrollmentRepository.findAllByStudentIdDetailed(student.getId())
                .stream()
                .anyMatch(enrollment -> "MATRICULADO".equals(enrollment.getStatus())
                        && enrollment.getSection().getId().equals(announcement.getSection().getId()));
        if (!enrolled) {
            throw new ExcepcionRecursoNoEncontrado("Comunicado", "id", announcementId);
        }

        ComunicadoLectura read = announcementReadRepository
                .findByAnnouncementIdAndStudentIdAndActiveTrue(announcementId, student.getId())
                .orElseGet(() -> {
                    ComunicadoLectura created = new ComunicadoLectura();
                    created.setAnnouncement(announcement);
                    created.setStudent(student);
                    created.setReadAt(LocalDateTime.now());
                    created.setActive(true);
                    return announcementReadRepository.save(created);
                });

        DtoComunicado dto = announcementMapper.toDto(announcement);
        dto.setRead(true);
        dto.setReadAt(read.getReadAt());
        return dto;
    }

    @Override
    @Transactional(readOnly = true)
    public DtoTrabajoCurso getStudentCoursework() {
        Estudiante student = currentStudent();

        List<Long> sectionIds = currentSectionIds(student.getId());

        DtoTrabajoCurso result = new DtoTrabajoCurso();
        if (sectionIds.isEmpty()) {
            return result;
        }

        result.setMaterials(materialRepository
                .findBySectionIdInAndActiveTrueOrderByPublishedAtDesc(sectionIds)
                .stream()
                .map(materialMapper::toDto)
                .toList());

        List<TareaCurso> tasks = taskRepository
                .findBySectionIdInAndActiveTrueOrderByDueDateAsc(sectionIds);
        if (tasks.isEmpty()) {
            return result;
        }

        Map<Long, DtoEntregaTarea> submissions = new HashMap<>();
        submissionRepository.findByStudentIdAndTaskIdInAndActiveTrue(
                        student.getId(),
                        tasks.stream().map(TareaCurso::getId).toList())
                .forEach(submission -> submissions.put(submission.getTask().getId(),
                        submissionMapper.toDto(submission)));

        result.setTasks(tasks.stream()
                .map(task -> {
                    DtoTarea dto = taskMapper.toDto(task);
                    dto.setSubmission(submissions.get(task.getId()));
                    return dto;
                })
                .toList());
        return result;
    }

    @Override
    @Transactional
    public DtoEntregaTarea submitTask(Long taskId, DtoEntregaRequest dto, MultipartFile file) {
        Usuario user = currentUser();
        Estudiante student = currentStudent();

        TareaCurso task = taskRepository.findById(taskId)
                .filter(TareaCurso::isActive)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Tarea", "id", taskId));

        boolean enrolled = enrollmentRepository.findAllByStudentIdDetailed(student.getId())
                .stream()
                .anyMatch(enrollment -> "MATRICULADO".equals(enrollment.getStatus())
                        && enrollment.getSection().getId().equals(task.getSection().getId()));
        if (!enrolled) {
            throw new ExcepcionRecursoNoEncontrado("Tarea", "id", taskId);
        }

        String content = trimToNull(dto.getContent());
        String link = trimToNull(dto.getLink());
        ServicioArchivos.ArchivoGuardado attachment = fileService.guardar(file, "entregas");
        if (content == null && link == null && attachment == null) {
            throw new ExcepcionApi("Debes registrar el contenido, un enlace o un archivo adjunto");
        }

        EntregaTarea submission = submissionRepository
                .findByTaskIdAndStudentIdAndActiveTrue(taskId, student.getId())
                .orElseGet(() -> {
                    EntregaTarea created = new EntregaTarea();
                    created.setTask(task);
                    created.setStudent(student);
                    created.setActive(true);
                    return created;
                });
        if (submission.getScore() != null) {
            throw new ExcepcionApi("La tarea ya fue calificada y no admite cambios");
        }

        boolean isNew = submission.getId() == null;
        submission.setContent(content);
        submission.setLink(link);
        if (attachment != null) {
            fileService.eliminar(submission.getAttachmentPath());
            submission.setAttachmentName(attachment.originalName());
            submission.setAttachmentPath(attachment.storedPath());
            submission.setAttachmentType(attachment.contentType());
            submission.setAttachmentSize(attachment.size());
        }
        submission.setSubmittedAt(LocalDateTime.now());
        EntregaTarea saved = submissionRepository.save(submission);

        auditService.log(user.getUsername(), isNew ? AccionAuditoria.CREATE : AccionAuditoria.UPDATE,
                "TAREAS", "Entrega de la tarea " + task.getTitle(),
                "/api/v1/portal/student/tasks/" + taskId + "/submission",
                "POST", null, "SUCCESS", null, "tb_entregas_tarea", saved.getId());

        String studentName = (student.getFirstName() + " " + student.getLastName()).trim();
        notificationService.notificarDocente(
                task.getSection().getTeacher(),
                "ENTREGA",
                (isNew ? "Nueva entrega: " : "Entrega actualizada: ") + task.getTitle(),
                studentName + " · " + task.getSection().getCourse().getCode()
                        + "-" + task.getSection().getCode(),
                "/my-sections/" + task.getSection().getId() + "?tab=coursework");

        return submissionMapper.toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public DtoEstadoCuenta getStudentAccount() {
        Estudiante student = currentStudent();

        DtoEstadoCuenta account = new DtoEstadoCuenta();
        for (PagoEstudiante payment : paymentRepository
                .findByStudentIdAndActiveTrueOrderByDueDateAsc(student.getId())) {
            var dto = paymentMapper.toDto(payment);
            account.getPayments().add(dto);
            if ("PAGADO".equals(payment.getStatus())) {
                account.setTotalPaid(account.getTotalPaid().add(payment.getAmount()));
            } else {
                account.setTotalPending(account.getTotalPending().add(payment.getAmount()));
                if (dto.isOverdue()) {
                    account.setOverdueCount(account.getOverdueCount() + 1);
                }
                if (account.getNextDueDate() == null
                        || payment.getDueDate().isBefore(account.getNextDueDate())) {
                    account.setNextDueDate(payment.getDueDate());
                    account.setNextConcept(payment.getConcept());
                }
            }
        }
        return account;
    }

    private List<Long> currentSectionIds(Long studentId) {
        return enrollmentRepository.findAllByStudentIdDetailed(studentId)
                .stream()
                .filter(Matricula::isActive)
                .filter(enrollment -> "MATRICULADO".equals(enrollment.getStatus()))
                .filter(enrollment -> enrollment.getSection() != null
                        && enrollment.getSection().getPeriod() != null)
                .filter(enrollment -> enrollment.getSection().getPeriod().isCurrent()
                        && enrollment.getSection().getPeriod().isActive())
                .map(enrollment -> enrollment.getSection().getId())
                .distinct()
                .toList();
    }

    private DtoPortalEstudiante.Curso buildCourse(Matricula enrollment, Estudiante student) {
        Seccion section = enrollment.getSection();
        DtoPortalEstudiante.Curso course = new DtoPortalEstudiante.Curso();
        course.setPeriodCode(section.getPeriod().getCode());
        course.setCourseCode(section.getCourse().getCode());
        course.setCourseName(section.getCourse().getName());
        course.setSectionCode(section.getCode());
        course.setSectionId(section.getId());
        course.setSchedule(section.getSchedule());
        course.setClassroom(section.getClassroom());
        course.setScheduleBlocks(scheduleBlocks(section.getId()));
        Docente teacher = section.getTeacher();
        if (teacher != null) {
            String firstName = teacher.getFirstName() == null ? "" : teacher.getFirstName();
            String lastName = teacher.getLastName() == null ? "" : teacher.getLastName();
            course.setTeacherName((firstName + " " + lastName).trim());
        }
        course.setCredits(section.getCourse().getCredits());
        course.setStatus(enrollment.getStatus());
        course.setEnrollmentDate(enrollment.getEnrollmentDate());

        for (Evaluacion evaluation : evaluationRepository
                .findBySectionIdAndActiveTrueOrderByDateAscIdAsc(section.getId())) {
            DtoPortalEstudiante.Nota grade = new DtoPortalEstudiante.Nota();
            grade.setEvaluationId(evaluation.getId());
            grade.setEvaluationName(evaluation.getName());
            grade.setType(evaluation.getType());
            grade.setWeight(evaluation.getWeight());
            grade.setMaxScore(evaluation.getMaxScore());
            grade.setDate(evaluation.getDate());
            if (evaluation.isPublished()) {
                gradeRepository.findByEvaluationIdAndStudentIdAndActiveTrueAndDeletedAtIsNull(
                                evaluation.getId(), student.getId())
                        .ifPresent(calificacion -> {
                            grade.setScore(calificacion.getScore());
                            grade.setObservation(calificacion.getObservation());
                        });
            }
            course.getGrades().add(grade);
        }

        long present = 0;
        long absent = 0;
        long late = 0;
        for (Asistencia attendance : attendanceRepository
                .findBySectionIdAndStudentIdAndActiveTrue(section.getId(), student.getId())) {
            switch (attendance.getStatus()) {
                case "AUSENTE" -> absent++;
                case "TARDANZA" -> late++;
                case "JUSTIFICADO", "PRESENTE" -> present++;
                default -> { }
            }
        }
        course.setPresent(present);
        course.setAbsent(absent);
        course.setLate(late);

        Acta acta = actaRepository.findBySectionId(section.getId()).orElse(null);
        course.setActaStatus(acta == null ? "ABIERTA" : acta.getStatus());
        if (acta != null) {
            for (ActaDetalle detail : actaDetailRepository.findByActaId(acta.getId())) {
                if (detail.getStudent().getId().equals(student.getId())) {
                    course.setAverage(detail.getAverage());
                    course.setApproved(detail.isApproved());
                    break;
                }
            }
        }
        return course;
    }

    @Override
    @Transactional(readOnly = true)
    public DtoActaPreview getTeacherActaPreview(Long sectionId) {
        Docente teacher = currentTeacher();
        Seccion section = sectionRepository.findByTeacherIdDetailed(teacher.getId())
                .stream()
                .filter(item -> item.getId().equals(sectionId))
                .findFirst()
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Sección", "id", sectionId));

        List<Evaluacion> evaluations = evaluationRepository
                .findBySectionIdAndActiveTrueOrderByDateAscIdAsc(sectionId);
        Map<Long, Map<Long, BigDecimal>> scoresByStudent = new HashMap<>();
        for (Calificacion grade : gradeRepository.findActiveBySectionId(sectionId)) {
            scoresByStudent
                    .computeIfAbsent(grade.getStudent().getId(), key -> new HashMap<>())
                    .put(grade.getEvaluation().getId(), grade.getScore());
        }

        BigDecimal totalWeight = evaluations.stream()
                .map(Evaluacion::getWeight)
                .filter(weight -> weight != null && weight.compareTo(BigDecimal.ZERO) > 0)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal minimum = minimumGrade();

        DtoActaPreview preview = new DtoActaPreview();
        preview.setSectionId(section.getId());
        preview.setPeriodCode(section.getPeriod().getCode());
        preview.setCourseCode(section.getCourse().getCode());
        preview.setCourseName(section.getCourse().getName());
        preview.setSectionCode(section.getCode());
        preview.setMinimumGrade(minimum);
        preview.setTotalWeight(totalWeight);

        boolean allStudentsGraded = true;
        for (Matricula enrollment : enrollmentRepository.findActiveBySectionId(sectionId)) {
            Estudiante student = enrollment.getStudent();
            Map<Long, BigDecimal> studentScores = scoresByStudent.getOrDefault(student.getId(), Map.of());
            BigDecimal weighted = BigDecimal.ZERO;
            int graded = 0;

            for (Evaluacion evaluation : evaluations) {
                BigDecimal score = studentScores.get(evaluation.getId());
                if (score == null) {
                    continue;
                }
                graded++;
                if (evaluation.getMaxScore() == null
                        || evaluation.getMaxScore().compareTo(BigDecimal.ZERO) <= 0
                        || evaluation.getWeight() == null
                        || evaluation.getWeight().compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                BigDecimal normalized = score.divide(evaluation.getMaxScore(), 4, RoundingMode.HALF_UP)
                        .multiply(TWENTY);
                weighted = weighted.add(normalized
                        .multiply(evaluation.getWeight())
                        .divide(HUNDRED, 4, RoundingMode.HALF_UP));
            }

            BigDecimal average = totalWeight.compareTo(BigDecimal.ZERO) > 0
                    ? weighted.divide(totalWeight.divide(HUNDRED, 4, RoundingMode.HALF_UP), 2, RoundingMode.HALF_UP)
                    : null;

            DtoActaPreview.Student item = new DtoActaPreview.Student();
            item.setStudentId(student.getId());
            item.setStudentCode(student.getCode());
            item.setStudentName(((student.getFirstName() == null ? "" : student.getFirstName()) + " "
                    + (student.getLastName() == null ? "" : student.getLastName())).trim());
            item.setAverage(average);
            item.setApproved(average == null ? null : average.compareTo(minimum) >= 0);
            item.setCredits(section.getCourse().getCredits());
            item.setGradedCount(graded);
            if (graded < evaluations.size()) {
                allStudentsGraded = false;
            }
            preview.getStudents().add(item);
        }
        preview.setComplete(totalWeight.compareTo(HUNDRED) == 0 && allStudentsGraded);
        return preview;
    }

    @Override
    @Transactional(readOnly = true)
    public DtoPortalDocente getTeacherSummary() {
        Docente teacher = currentTeacher();

        DtoPortalDocente summary = new DtoPortalDocente();
        summary.setCode(teacher.getCode());
        summary.setName((teacher.getFirstName() + " " + teacher.getLastName()).trim());
        summary.setFaculty(teacher.getFaculty() == null ? null : teacher.getFaculty().getName());

        for (Seccion section : sectionRepository.findByTeacherIdDetailed(teacher.getId())) {
            DtoPortalDocente.Seccion item = new DtoPortalDocente.Seccion();
            item.setId(section.getId());
            item.setPeriodCode(section.getPeriod().getCode());
            item.setCourseCode(section.getCourse().getCode());
            item.setCourseName(section.getCourse().getName());
            item.setSectionCode(section.getCode());
            item.setStudents(enrollmentRepository.countActiveBySectionId(section.getId()));
            item.setEvaluations(evaluationRepository
                    .findBySectionIdAndActiveTrueOrderByDateAscIdAsc(section.getId()).size());
            item.setActaStatus(actaRepository.findBySectionId(section.getId())
                    .map(Acta::getStatus)
                    .orElse("ABIERTA"));
            item.setSchedule(section.getSchedule());
            item.setClassroom(section.getClassroom());
            item.setPendingSubmissions(submissionRepository.countPendingBySectionId(section.getId()));
            item.setPendingJustifications(justificationRepository
                    .countBySectionIdAndStatusAndActiveTrue(section.getId(), "PENDIENTE"));
            summary.getSections().add(item);
        }
        return summary;
    }

    private BigDecimal minimumGrade() {
        return parameterRepository.findByKey(PARAM_MIN_GRADE)
                .map(ParametroSistema::getValue)
                .map(String::trim)
                .map(value -> {
                    try {
                        return new BigDecimal(value);
                    } catch (NumberFormatException ex) {
                        return new BigDecimal("12");
                    }
                })
                .orElse(new BigDecimal("12"));
    }

    private List<DtoPortalEstudiante.Horario> scheduleBlocks(Long sectionId) {
        return scheduleRepository.findBySectionIdAndActiveTrueOrderByDayAscStartTimeAsc(sectionId)
                .stream()
                .map(block -> {
                    DtoPortalEstudiante.Horario item = new DtoPortalEstudiante.Horario();
                    item.setDay(block.getDay());
                    item.setStartTime(block.getStartTime() == null ? null : block.getStartTime().format(TIME_FORMAT));
                    item.setEndTime(block.getEndTime() == null ? null : block.getEndTime().format(TIME_FORMAT));
                    item.setClassroom(block.getClassroom());
                    return item;
                })
                .toList();
    }

    private DtoPortalEstudiante.Plan buildPlan(Estudiante student,
                                               List<DtoPortalEstudiante.Curso> currentCourses) {
        if (student.getCareer() == null) {
            return null;
        }
        PlanEstudio plan = planRepository
                .findFirstByCareerIdAndActiveTrueOrderByIdDesc(student.getCareer().getId())
                .orElse(null);
        if (plan == null) {
            return null;
        }
        List<PlanCurso> planCourses = planCourseRepository
                .findByPlanIdAndActiveTrueOrderByCycleAscCourseCodeAsc(plan.getId());
        if (planCourses.isEmpty()) {
            return null;
        }

        Set<String> approved = new HashSet<>();
        for (Matricula enrollment : enrollmentRepository.findAllByStudentIdDetailed(student.getId())) {
            if (isApproved(enrollment, student.getId())) {
                approved.add(enrollment.getSection().getCourse().getCode());
            }
        }
        Set<String> inProgress = new HashSet<>();
        currentCourses.forEach(course -> inProgress.add(course.getCourseCode()));

        DtoPortalEstudiante.Plan result = new DtoPortalEstudiante.Plan();
        result.setCode(plan.getCode());
        result.setName(plan.getName());

        int totalCredits = 0;
        int approvedCredits = 0;
        for (PlanCurso planCourse : planCourses) {
            String courseCode = planCourse.getCourse().getCode();
            int credits = planCourse.getCourse().getCredits();
            String status = approved.contains(courseCode)
                    ? "APROBADO"
                    : inProgress.contains(courseCode) ? "EN_CURSO" : "PENDIENTE";

            DtoPortalEstudiante.PlanCourse item = new DtoPortalEstudiante.PlanCourse();
            item.setCourseCode(courseCode);
            item.setCourseName(planCourse.getCourse().getName());
            item.setCycle(planCourse.getCycle());
            item.setCredits(credits);
            item.setMandatory(planCourse.isMandatory());
            item.setStatus(status);
            result.getCourses().add(item);

            totalCredits += credits;
            if ("APROBADO".equals(status)) {
                approvedCredits += credits;
            }
        }

        result.setTotalCredits(totalCredits);
        result.setApprovedCredits(approvedCredits);
        result.setProgressPercent(totalCredits == 0
                ? 0
                : (int) Math.round(approvedCredits * 100.0 / totalCredits));
        return result;
    }

    private boolean isApproved(Matricula enrollment, Long studentId) {
        Acta acta = actaRepository.findBySectionId(enrollment.getSection().getId()).orElse(null);
        if (acta == null || !"CERRADA".equalsIgnoreCase(acta.getStatus())) {
            return false;
        }
        return actaDetailRepository.findByActaId(acta.getId()).stream()
                .anyMatch(detail -> detail.getStudent().getId().equals(studentId) && detail.isApproved());
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private Usuario currentUser() {
        String username = UtilidadesSeguridad.getCurrentUsername();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Usuario", "username", username));
    }

    private Estudiante currentStudent() {
        Usuario user = currentUser();
        Estudiante student = studentRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado(
                        "Ficha de estudiante", "usuario", user.getUsername()));
        if (!student.isActive()) {
            throw new ExcepcionApi(
                    "Tu ficha de estudiante está desactivada. Contacta a la administración.",
                    HttpStatus.FORBIDDEN);
        }
        return student;
    }

    private Docente currentTeacher() {
        Usuario user = currentUser();
        Docente teacher = teacherRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado(
                        "Ficha de docente", "usuario", user.getUsername()));
        if (!teacher.isActive()) {
            throw new ExcepcionApi(
                    "Tu ficha de docente está desactivada. Contacta a la administración.",
                    HttpStatus.FORBIDDEN);
        }
        return teacher;
    }
}
