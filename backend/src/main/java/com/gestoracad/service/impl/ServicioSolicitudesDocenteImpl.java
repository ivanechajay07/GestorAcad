package com.gestoracad.service.impl;

import com.gestoracad.audit.AccionAuditoria;
import com.gestoracad.dto.DtoActa;
import com.gestoracad.dto.DtoCambioNotaRequest;
import com.gestoracad.dto.DtoLibroNotas;
import com.gestoracad.dto.DtoRectificacionActaRequest;
import com.gestoracad.dto.DtoResolucionRevisionNota;
import com.gestoracad.dto.DtoResolucionSolicitudDocente;
import com.gestoracad.dto.DtoRevisionNotaRequest;
import com.gestoracad.dto.DtoSolicitudDocente;
import com.gestoracad.entity.Acta;
import com.gestoracad.entity.Calificacion;
import com.gestoracad.entity.Docente;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.Evaluacion;
import com.gestoracad.entity.Matricula;
import com.gestoracad.entity.Seccion;
import com.gestoracad.entity.SolicitudDocente;
import com.gestoracad.entity.Usuario;
import com.gestoracad.exception.ExcepcionApi;
import com.gestoracad.exception.ExcepcionRecursoNoEncontrado;
import com.gestoracad.repository.RepositorioActa;
import com.gestoracad.repository.RepositorioCalificacion;
import com.gestoracad.repository.RepositorioDocente;
import com.gestoracad.repository.RepositorioEstudiante;
import com.gestoracad.repository.RepositorioEvaluacion;
import com.gestoracad.repository.RepositorioMatricula;
import com.gestoracad.repository.RepositorioSeccion;
import com.gestoracad.repository.RepositorioSolicitudDocente;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.security.UtilidadesSeguridad;
import com.gestoracad.service.ServicioAuditoria;
import com.gestoracad.service.ServicioEvaluacionAcademica;
import com.gestoracad.service.ServicioNotificacion;
import com.gestoracad.service.ServicioSolicitudesDocente;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;

@Service
public class ServicioSolicitudesDocenteImpl implements ServicioSolicitudesDocente {

    private static final String GRADE_CHANGE = "CAMBIO_NOTA";
    private static final String ACT_RECTIFICATION = "RECTIFICACION_ACTA";
    private static final String ACT_CLOSURE = "CIERRE_ACTA";
    private static final String GRADE_REVIEW = "REVISION_NOTA";
    private static final String PENDING = "PENDIENTE";
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final Set<String> COORDINATOR_TYPES = Set.of(GRADE_CHANGE, ACT_RECTIFICATION, ACT_CLOSURE);

    private final RepositorioSolicitudDocente requestRepository;
    private final RepositorioUsuario userRepository;
    private final RepositorioDocente teacherRepository;
    private final RepositorioEstudiante studentRepository;
    private final RepositorioSeccion sectionRepository;
    private final RepositorioEvaluacion evaluationRepository;
    private final RepositorioMatricula enrollmentRepository;
    private final RepositorioCalificacion gradeRepository;
    private final RepositorioActa actaRepository;
    private final ServicioEvaluacionAcademica evaluationService;
    private final ServicioNotificacion notificationService;
    private final ServicioAuditoria auditService;

    public ServicioSolicitudesDocenteImpl(RepositorioSolicitudDocente requestRepository,
                                          RepositorioUsuario userRepository,
                                          RepositorioDocente teacherRepository,
                                          RepositorioEstudiante studentRepository,
                                          RepositorioSeccion sectionRepository,
                                          RepositorioEvaluacion evaluationRepository,
                                          RepositorioMatricula enrollmentRepository,
                                          RepositorioCalificacion gradeRepository,
                                          RepositorioActa actaRepository,
                                          ServicioEvaluacionAcademica evaluationService,
                                          ServicioNotificacion notificationService,
                                          ServicioAuditoria auditService) {
        this.requestRepository = requestRepository;
        this.userRepository = userRepository;
        this.teacherRepository = teacherRepository;
        this.studentRepository = studentRepository;
        this.sectionRepository = sectionRepository;
        this.evaluationRepository = evaluationRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.gradeRepository = gradeRepository;
        this.actaRepository = actaRepository;
        this.evaluationService = evaluationService;
        this.notificationService = notificationService;
        this.auditService = auditService;
    }

    @Override
    @Transactional
    public DtoSolicitudDocente createGradeChange(Long evaluationId, Long studentId,
                                                 DtoCambioNotaRequest dto,
                                                 String clientIp, String userAgent) {
        Docente teacher = currentTeacher();
        Evaluacion evaluation = ownedEvaluation(evaluationId, teacher);
        Estudiante student = ensureEnrolled(evaluation.getSection().getId(), studentId);
        BigDecimal newScore = dto.getNewScore();
        if (newScore == null || newScore.compareTo(BigDecimal.ZERO) < 0
                || newScore.compareTo(evaluation.getMaxScore()) > 0) {
            throw new ExcepcionApi("La nota debe estar entre 0 y " + evaluation.getMaxScore());
        }
        if (requestRepository.existsByTypeAndEvaluationIdAndStudentIdAndStatusAndActiveTrue(
                GRADE_CHANGE, evaluationId, studentId, PENDING)) {
            throw new ExcepcionApi("Ya existe una solicitud pendiente para este estudiante");
        }
        Calificacion grade = gradeRepository
                .findByEvaluationIdAndStudentId(evaluationId, studentId)
                .orElse(null);
        BigDecimal oldScore = grade == null ? null : grade.getScore();
        if (oldScore != null && oldScore.compareTo(newScore) == 0) {
            throw new ExcepcionApi("La nueva nota es igual a la nota actual");
        }

        SolicitudDocente request = new SolicitudDocente();
        request.setType(GRADE_CHANGE);
        request.setSection(evaluation.getSection());
        request.setTeacher(teacher);
        request.setEvaluation(evaluation);
        request.setStudent(student);
        request.setOldScore(oldScore);
        request.setNewScore(newScore);
        request.setReason(dto.getReason().trim());
        request.setStatus(PENDING);
        request.setActive(true);
        SolicitudDocente saved = requestRepository.save(request);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.CREATE, "SOLICITUDES",
                "Solicitud de cambio de nota: " + evaluation.getName() + " · " + student.getCode(),
                "/api/v1/portal/teacher/evaluations/" + evaluationId + "/change-requests",
                "POST", clientIp, "SUCCESS", userAgent, "tb_solicitudes_docente", saved.getId());
        return toDto(saved);
    }

    @Override
    @Transactional
    public DtoSolicitudDocente createActaRectification(Long sectionId,
                                                       DtoRectificacionActaRequest dto,
                                                       String clientIp, String userAgent) {
        Docente teacher = currentTeacher();
        Seccion section = ownedSection(sectionId, teacher);
        if (!"CERRADA".equals(evaluationService.getActa(sectionId).getStatus())) {
            throw new ExcepcionApi("Solo se puede solicitar rectificación de un acta cerrada");
        }
        if (requestRepository.existsByTypeAndSectionIdAndStatusAndActiveTrue(
                ACT_RECTIFICATION, sectionId, PENDING)) {
            throw new ExcepcionApi("Ya existe una solicitud de rectificación pendiente para esta sección");
        }

        SolicitudDocente request = new SolicitudDocente();
        request.setType(ACT_RECTIFICATION);
        request.setSection(section);
        request.setTeacher(teacher);
        request.setReason(dto.getReason().trim());
        request.setStatus(PENDING);
        request.setActive(true);
        SolicitudDocente saved = requestRepository.save(request);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.CREATE, "SOLICITUDES",
                "Solicitud de rectificación de acta: " + section.getCourse().getCode() + "-" + section.getCode(),
                "/api/v1/portal/teacher/sections/" + sectionId + "/act-rectification-requests",
                "POST", clientIp, "SUCCESS", userAgent, "tb_solicitudes_docente", saved.getId());
        return toDto(saved);
    }

    @Override
    @Transactional
    public DtoSolicitudDocente createActaClosureRequest(Long sectionId,
                                                        DtoRectificacionActaRequest dto,
                                                        String clientIp, String userAgent) {
        Docente teacher = currentTeacher();
        Seccion section = ownedSection(sectionId, teacher);
        DtoActa acta = evaluationService.getActa(sectionId);
        if ("CERRADA".equals(acta.getStatus())) {
            throw new ExcepcionApi("El acta de esta sección ya está cerrada");
        }
        DtoLibroNotas gradebook = evaluationService.getGradebook(sectionId);
        if (gradebook.getEvaluationCount() == 0) {
            throw new ExcepcionApi("No se puede solicitar el cierre sin evaluaciones registradas");
        }
        if (gradebook.getTotalWeight() == null
                || gradebook.getTotalWeight().compareTo(HUNDRED) != 0) {
            throw new ExcepcionApi("La suma de pesos debe ser exactamente 100 para solicitar el cierre del acta (actual: "
                    + (gradebook.getTotalWeight() == null ? "0" : gradebook.getTotalWeight()) + ")");
        }
        evaluationService.validateActaClosure(sectionId);
        if (requestRepository.existsByTypeAndSectionIdAndStatusAndActiveTrue(
                ACT_CLOSURE, sectionId, PENDING)) {
            throw new ExcepcionApi("Ya existe una solicitud de cierre pendiente para esta sección");
        }

        SolicitudDocente request = new SolicitudDocente();
        request.setType(ACT_CLOSURE);
        request.setSection(section);
        request.setTeacher(teacher);
        request.setReason(dto.getReason().trim());
        request.setStatus(PENDING);
        request.setActive(true);
        SolicitudDocente saved = requestRepository.save(request);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.CREATE, "SOLICITUDES",
                "Solicitud de cierre de acta: " + section.getCourse().getCode() + "-" + section.getCode(),
                "/api/v1/portal/teacher/sections/" + sectionId + "/act-closure-requests",
                "POST", clientIp, "SUCCESS", userAgent, "tb_solicitudes_docente", saved.getId());
        return toDto(saved);
    }

    @Override
    @Transactional
    public DtoSolicitudDocente createReviewRequest(Long evaluationId, DtoRevisionNotaRequest dto,
                                                   String clientIp, String userAgent) {
        Estudiante student = currentStudent();
        Evaluacion evaluation = evaluationRepository.findById(evaluationId)
                .filter(Evaluacion::isActive)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Evaluación", "id", evaluationId));
        if (!evaluation.isPublished()) {
            throw new ExcepcionApi("Solo puedes solicitar la revisión de evaluaciones publicadas");
        }
        Seccion section = evaluation.getSection();
        if (section.getTeacher() == null) {
            throw new ExcepcionApi("La sección no tiene un docente asignado");
        }
        ensureEnrolled(section.getId(), student.getId());
        Calificacion grade = gradeRepository.findByEvaluationIdAndStudentId(evaluationId, student.getId())
                .filter(Calificacion::isActive)
                .filter(item -> item.getScore() != null)
                .orElseThrow(() -> new ExcepcionApi("No existe una nota registrada para esta evaluación"));
        if (requestRepository.existsByTypeAndEvaluationIdAndStudentIdAndStatusAndActiveTrue(
                GRADE_REVIEW, evaluationId, student.getId(), PENDING)) {
            throw new ExcepcionApi("Ya existe una solicitud de revisión pendiente para esta evaluación");
        }

        SolicitudDocente request = new SolicitudDocente();
        request.setType(GRADE_REVIEW);
        request.setSection(section);
        request.setTeacher(section.getTeacher());
        request.setEvaluation(evaluation);
        request.setStudent(student);
        request.setOldScore(grade.getScore());
        request.setNewScore(null);
        request.setReason(dto.getReason().trim());
        request.setStatus(PENDING);
        request.setActive(true);
        SolicitudDocente saved = requestRepository.save(request);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.CREATE, "SOLICITUDES",
                "Solicitud de revisión de nota: " + evaluation.getName() + " · " + student.getCode(),
                "/api/v1/portal/student/evaluations/" + evaluationId + "/review-requests",
                "POST", clientIp, "SUCCESS", userAgent, "tb_solicitudes_docente", saved.getId());
        notificationService.notificarDocente(section.getTeacher(), "SOLICITUD",
                "Nueva revisión de nota",
                evaluation.getName() + " · " + student.getCode(),
                "/my-sections/" + section.getId() + "?tab=grades");
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoSolicitudDocente> getSectionRequests(Long sectionId) {
        Docente teacher = currentTeacher();
        ownedSection(sectionId, teacher);
        return requestRepository.findBySectionIdAndActiveTrueOrderByCreatedAtDesc(sectionId)
                .stream()
                .filter(request -> !GRADE_REVIEW.equals(request.getType()))
                .map(this::toDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoSolicitudDocente> getSectionGradeReviews(Long sectionId) {
        Docente teacher = currentTeacher();
        ownedSection(sectionId, teacher);
        return requestRepository.findBySectionIdAndTypeAndActiveTrueOrderByCreatedAtDesc(sectionId, GRADE_REVIEW)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoSolicitudDocente> getStudentReviewRequests() {
        Estudiante student = currentStudent();
        return requestRepository.findByStudentIdAndTypeAndActiveTrueOrderByCreatedAtDesc(student.getId(), GRADE_REVIEW)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoSolicitudDocente> listRequests() {
        return requestRepository.findByActiveTrueOrderByCreatedAtDesc()
                .stream()
                .filter(request -> COORDINATOR_TYPES.contains(request.getType()))
                .map(this::toDto)
                .toList();
    }

    @Override
    @Transactional
    public DtoSolicitudDocente resolveRequest(Long requestId,
                                              DtoResolucionSolicitudDocente dto,
                                              String clientIp, String userAgent) {
        SolicitudDocente request = requestRepository.findById(requestId)
                .filter(SolicitudDocente::isActive)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Solicitud", "id", requestId));
        if (!PENDING.equals(request.getStatus())) {
            throw new ExcepcionApi("La solicitud ya fue resuelta");
        }
        if (!COORDINATOR_TYPES.contains(request.getType())) {
            throw new ExcepcionApi("Esta solicitud debe ser resuelta por el docente de la sección");
        }
        boolean approve = Boolean.TRUE.equals(dto.getApprove());
        String reviewer = UtilidadesSeguridad.getCurrentUsername();
        SolicitudDocente origin = request.getOrigin();

        if (approve) {
            if (GRADE_CHANGE.equals(request.getType())) {
                applyGradeChange(request, clientIp, userAgent);
            } else if (ACT_RECTIFICATION.equals(request.getType())) {
                evaluationService.reopenActa(request.getSection().getId(),
                        "Rectificación aprobada: " + request.getReason(),
                        clientIp, userAgent);
            } else if (ACT_CLOSURE.equals(request.getType())) {
                closeAndSignActa(request, clientIp, userAgent);
            }
        }

        request.setStatus(approve ? "APROBADA" : "RECHAZADA");
        request.setReviewedBy(reviewer);
        request.setReviewedAt(LocalDateTime.now());
        request.setResponse(trimToMax(dto.getResponse(), 500));
        SolicitudDocente saved = requestRepository.save(request);

        if (origin != null) {
            updateOriginReview(origin, approve, request.getResponse(), reviewer);
        }

        auditService.log(reviewer, AccionAuditoria.UPDATE, "SOLICITUDES",
                "Solicitud docente " + (approve ? "aprobada" : "rechazada") + ": " + request.getType(),
                "/api/v1/coordinator/requests/" + requestId,
                "PUT", clientIp, "SUCCESS", userAgent, "tb_solicitudes_docente", requestId);

        notificationService.notificarDocente(
                request.getTeacher(),
                "SOLICITUD",
                approve ? "Solicitud aprobada" : "Solicitud rechazada",
                request.getReason(),
                request.getType().equals(GRADE_CHANGE)
                        ? "/my-sections/" + request.getSection().getId() + "?tab=grades"
                        : "/my-sections/" + request.getSection().getId() + "?tab=act");

        if (GRADE_CHANGE.equals(request.getType())) {
            notifyStudentCoordinationResult(request, origin, approve);
        }
        return toDto(saved);
    }

    private void updateOriginReview(SolicitudDocente origin, boolean approve,
                                    String response, String reviewer) {
        String finalResponse;
        if (approve) {
            String confirmation = "Aprobada por coordinación. Nota actualizada.";
            finalResponse = response == null ? confirmation : trimToMax(response + " " + confirmation, 500);
            origin.setStatus("APROBADA");
        } else {
            finalResponse = response == null
                    ? "Cambio de nota rechazado por coordinación"
                    : trimToMax(response, 500);
            origin.setStatus("RECHAZADA");
        }
        origin.setResponse(finalResponse);
        origin.setReviewedBy(reviewer);
        origin.setReviewedAt(LocalDateTime.now());
        requestRepository.save(origin);
    }

    private void notifyStudentCoordinationResult(SolicitudDocente request,
                                                 SolicitudDocente origin, boolean approve) {
        if (approve && origin != null) {
            notificationService.notificarEstudiante(
                    request.getStudent(),
                    "NOTA",
                    "Revisión de nota aprobada por coordinación",
                    "La nueva nota es " + request.getNewScore() + " / "
                            + request.getEvaluation().getMaxScore() + ".",
                    "/my-progress?view=cursos");
            return;
        }
        if (!approve) {
            String title = origin != null
                    ? "Revisión de nota rechazada por coordinación"
                    : "Cambio de nota rechazado";
            String message = request.getResponse() != null
                    ? request.getResponse()
                    : "La solicitud no fue aprobada por coordinación.";
            notificationService.notificarEstudiante(
                    request.getStudent(), "NOTA", title, message, "/my-progress?view=cursos");
        }
    }

    @Override
    @Transactional
    public DtoSolicitudDocente resolveGradeReview(Long requestId,
                                                  DtoResolucionRevisionNota dto,
                                                  String clientIp, String userAgent) {
        Docente teacher = currentTeacher();
        SolicitudDocente review = requestRepository.findById(requestId)
                .filter(SolicitudDocente::isActive)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Revisión", "id", requestId));
        if (!GRADE_REVIEW.equals(review.getType())) {
            throw new ExcepcionApi("La solicitud indicada no es una revisión de nota");
        }
        ownedSection(review.getSection().getId(), teacher);
        if (!PENDING.equals(review.getStatus())) {
            throw new ExcepcionApi("La revisión ya fue resuelta");
        }

        boolean approve = Boolean.TRUE.equals(dto.getApprove());
        String reviewer = UtilidadesSeguridad.getCurrentUsername();
        String response = trimToMax(dto.getResponse(), 500);

        if (approve) {
            BigDecimal newScore = dto.getNewScore();
            Evaluacion evaluation = review.getEvaluation();
            if (evaluation == null) {
                throw new ExcepcionApi("La revisión no tiene una evaluación asociada");
            }
            if (newScore == null) {
                throw new ExcepcionApi("Debes indicar la nueva nota propuesta");
            }
            if (newScore.compareTo(BigDecimal.ZERO) < 0
                    || newScore.compareTo(evaluation.getMaxScore()) > 0) {
                throw new ExcepcionApi("La nota debe estar entre 0 y " + evaluation.getMaxScore());
            }
            if (review.getOldScore() != null && review.getOldScore().compareTo(newScore) == 0) {
                throw new ExcepcionApi("La nueva nota es igual a la nota actual");
            }
            if (requestRepository.existsByTypeAndEvaluationIdAndStudentIdAndStatusAndActiveTrue(
                    GRADE_CHANGE, evaluation.getId(), review.getStudent().getId(), PENDING)) {
                throw new ExcepcionApi("Ya existe una solicitud de cambio de nota pendiente para esta evaluación");
            }

            String reason = "Revisión de nota aprobada: " + review.getReason();
            if (response != null) {
                reason += ". " + response;
            }
            SolicitudDocente change = new SolicitudDocente();
            change.setType(GRADE_CHANGE);
            change.setSection(review.getSection());
            change.setTeacher(review.getTeacher());
            change.setEvaluation(evaluation);
            change.setStudent(review.getStudent());
            change.setOldScore(review.getOldScore());
            change.setNewScore(newScore);
            change.setReason(trimToMax(reason, 1000));
            change.setStatus(PENDING);
            change.setActive(true);
            change.setOrigin(review);
            SolicitudDocente savedChange = requestRepository.save(change);

            review.setStatus("APROBADA");
            review.setReviewedBy(reviewer);
            review.setReviewedAt(LocalDateTime.now());
            review.setResponse("Enviada a coordinación");
            SolicitudDocente saved = requestRepository.save(review);

            auditService.log(reviewer, AccionAuditoria.CREATE, "SOLICITUDES",
                    "Revisión de nota aprobada y derivada a coordinación: "
                            + evaluation.getName() + " · " + review.getStudent().getCode(),
                    "/api/v1/portal/teacher/grade-reviews/" + requestId,
                    "PUT", clientIp, "SUCCESS", userAgent, "tb_solicitudes_docente", savedChange.getId());
            notificationService.notificarEstudiante(review.getStudent(), "NOTA",
                    "Revisión de nota aprobada",
                    "Tu solicitud fue enviada a coordinación para el cambio de nota.",
                    "/my-progress?view=cursos");
            return toDto(saved);
        }

        if (response == null) {
            throw new ExcepcionApi("Debes indicar el motivo del rechazo");
        }
        review.setStatus("RECHAZADA");
        review.setReviewedBy(reviewer);
        review.setReviewedAt(LocalDateTime.now());
        review.setResponse(response);
        SolicitudDocente saved = requestRepository.save(review);

        auditService.log(reviewer, AccionAuditoria.UPDATE, "SOLICITUDES",
                "Revisión de nota rechazada: " + review.getReason(),
                "/api/v1/portal/teacher/grade-reviews/" + requestId,
                "PUT", clientIp, "SUCCESS", userAgent, "tb_solicitudes_docente", requestId);
        notificationService.notificarEstudiante(review.getStudent(), "NOTA",
                "Revisión de nota rechazada",
                response,
                "/my-progress?view=cursos");
        return toDto(saved);
    }

    @Override
    @Transactional
    public DtoActa cerrarActaFirmada(Long sectionId, String clientIp, String userAgent) {
        String reviewer = UtilidadesSeguridad.getCurrentUsername();
        DtoActa acta = evaluationService.closeActa(sectionId, clientIp, userAgent);
        Acta entity = applySignature(acta, reviewer);
        if (entity.getSignatureHash() == null || entity.getSignatureHash().isBlank()) {
            throw new ExcepcionApi("No se pudo firmar el acta: el hash de firma es obligatorio");
        }
        acta.setSignatureHash(entity.getSignatureHash());
        acta.setSignedBy(entity.getSignedBy());
        acta.setSignedAt(entity.getSignedAt());

        auditService.log(reviewer, AccionAuditoria.UPDATE, "EVALUACION",
                "Acta cerrada y firmada: " + acta.getCourseCode() + "-" + acta.getSectionCode()
                        + " · SHA-256 " + entity.getSignatureHash(),
                "/api/v1/sections/" + sectionId + "/act/close",
                "POST", clientIp, "SUCCESS", userAgent, "tb_actas", entity.getId());
        return acta;
    }

    private void closeAndSignActa(SolicitudDocente request, String clientIp, String userAgent) {
        cerrarActaFirmada(request.getSection().getId(), clientIp, userAgent);
    }

    private Acta applySignature(DtoActa acta, String reviewer) {
        String signature = computeActaSignature(acta);
        Acta entity = actaRepository.findBySectionId(acta.getSectionId())
                .orElseThrow(() -> new ExcepcionApi("No se encontró el acta recién cerrada"));
        entity.setSignatureHash(signature);
        entity.setSignedBy(reviewer);
        entity.setSignedAt(LocalDateTime.now());
        return actaRepository.save(entity);
    }

    private String computeActaSignature(DtoActa acta) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(canonicalActa(acta).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no está disponible", ex);
        }
    }

    private String canonicalActa(DtoActa acta) {
        StringBuilder canonical = new StringBuilder("ACTA|v1");
        canonical.append("|seccion=").append(text(acta.getSectionId()))
                .append("|periodo=").append(text(acta.getPeriodCode()))
                .append("|curso=").append(text(acta.getCourseCode()))
                .append("|nombre=").append(text(acta.getCourseName()))
                .append("|codigo=").append(text(acta.getSectionCode()))
                .append("|estado=").append(text(acta.getStatus()));
        List<DtoActa.DtoActaDetalle> details = new ArrayList<>(acta.getDetails());
        details.sort(Comparator
                .comparing((DtoActa.DtoActaDetalle detail) -> text(detail.getStudentCode()))
                .thenComparing(detail -> detail.getStudentId() == null ? 0L : detail.getStudentId()));
        int approved = 0;
        int credits = 0;
        canonical.append("|estudiantes=");
        for (DtoActa.DtoActaDetalle detail : details) {
            canonical.append('[')
                    .append(text(detail.getStudentCode())).append(':')
                    .append(text(detail.getAverage())).append(':')
                    .append(detail.isApproved()).append(':')
                    .append(detail.getCredits())
                    .append(']');
            if (detail.isApproved()) {
                approved++;
                credits += detail.getCredits();
            }
        }
        canonical.append("|aprobados=").append(approved)
                .append("|creditos=").append(credits);
        return canonical.toString();
    }

    private void applyGradeChange(SolicitudDocente request, String clientIp, String userAgent) {
        Evaluacion evaluation = request.getEvaluation();
        Estudiante student = request.getStudent();
        boolean closed = "CERRADA".equals(evaluationService.getActa(evaluation.getSection().getId()).getStatus());
        if (closed) {
            evaluationService.reopenActa(evaluation.getSection().getId(),
                    "Cambio de nota aprobado: " + request.getReason(),
                    clientIp, userAgent);
        }
        Calificacion grade = gradeRepository
                .findByEvaluationIdAndStudentId(evaluation.getId(), student.getId())
                .orElseGet(() -> {
                    Calificacion created = new Calificacion();
                    created.setEvaluation(evaluation);
                    created.setStudent(student);
                    created.setActive(true);
                    return created;
                });
        grade.setScore(request.getNewScore());
        gradeRepository.save(grade);
        if (closed) {
            cerrarActaFirmada(evaluation.getSection().getId(), clientIp, userAgent);
        }
        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.UPDATE, "EVALUACION",
                "Nota actualizada por solicitud aprobada: " + student.getCode()
                        + " de " + (request.getOldScore() == null ? "—" : request.getOldScore())
                        + " a " + request.getNewScore(),
                "/api/v1/evaluations/" + evaluation.getId() + "/grades",
                "PUT", clientIp, "SUCCESS", userAgent, "tb_calificaciones", evaluation.getId());
        notificationService.notificarEstudiante(
                student,
                "NOTA",
                "Nota actualizada: " + evaluation.getName(),
                "La nueva nota es " + request.getNewScore() + " / " + evaluation.getMaxScore() + ".",
                "/my-progress?view=cursos");
    }

    private DtoSolicitudDocente toDto(SolicitudDocente request) {
        DtoSolicitudDocente dto = new DtoSolicitudDocente();
        dto.setId(request.getId());
        dto.setType(request.getType());
        Seccion section = request.getSection();
        dto.setSectionId(section.getId());
        dto.setPeriodCode(section.getPeriod().getCode());
        dto.setCourseCode(section.getCourse().getCode());
        dto.setCourseName(section.getCourse().getName());
        dto.setSectionCode(section.getCode());
        dto.setTeacherId(request.getTeacher().getId());
        dto.setTeacherName((request.getTeacher().getFirstName() + " " + request.getTeacher().getLastName()).trim());
        if (request.getEvaluation() != null) {
            dto.setEvaluationId(request.getEvaluation().getId());
            dto.setEvaluationName(request.getEvaluation().getName());
        }
        if (request.getStudent() != null) {
            dto.setStudentId(request.getStudent().getId());
            dto.setStudentCode(request.getStudent().getCode());
            dto.setStudentName((request.getStudent().getFirstName() + " "
                    + request.getStudent().getLastName()).trim());
        }
        dto.setOriginId(request.getOrigin() == null ? null : request.getOrigin().getId());
        dto.setOldScore(request.getOldScore());
        dto.setNewScore(request.getNewScore());
        dto.setReason(request.getReason());
        dto.setStatus(request.getStatus());
        dto.setReviewedBy(request.getReviewedBy());
        dto.setReviewedAt(toInstant(request.getReviewedAt()));
        dto.setResponse(request.getResponse());
        dto.setCreatedAt(toInstant(request.getCreatedAt()));
        return dto;
    }

    private Docente currentTeacher() {
        Usuario user = currentUser();
        Docente teacher = teacherRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Ficha de docente", "usuario", user.getUsername()));
        if (!teacher.isActive()) {
            throw new ExcepcionApi(
                    "Tu ficha de docente está desactivada. Contacta a la administración.",
                    HttpStatus.FORBIDDEN);
        }
        return teacher;
    }

    private Estudiante currentStudent() {
        Usuario user = currentUser();
        Estudiante student = studentRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Ficha de estudiante", "usuario", user.getUsername()));
        if (!student.isActive()) {
            throw new ExcepcionApi(
                    "Tu ficha de estudiante está desactivada. Contacta a la administración.",
                    HttpStatus.FORBIDDEN);
        }
        return student;
    }

    private Usuario currentUser() {
        String username = UtilidadesSeguridad.getCurrentUsername();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Usuario", "username", username));
    }

    private Seccion ownedSection(Long sectionId, Docente teacher) {
        Seccion section = sectionRepository.findById(sectionId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Sección", "id", sectionId));
        if (section.getTeacher() == null || !section.getTeacher().getId().equals(teacher.getId())) {
            throw new ExcepcionApi("No tienes acceso a esta sección", HttpStatus.FORBIDDEN);
        }
        return section;
    }

    private Evaluacion ownedEvaluation(Long evaluationId, Docente teacher) {
        Evaluacion evaluation = evaluationRepository.findById(evaluationId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Evaluación", "id", evaluationId));
        ownedSection(evaluation.getSection().getId(), teacher);
        return evaluation;
    }

    private Estudiante ensureEnrolled(Long sectionId, Long studentId) {
        Matricula enrollment = enrollmentRepository.findByStudentIdAndSectionId(studentId, sectionId)
                .filter(Matricula::isActive)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Matrícula", "sección", sectionId));
        return enrollment.getStudent();
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String trimToMax(String value, int maxLength) {
        String trimmed = trimToNull(value);
        if (trimmed == null) return null;
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }

    private String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private Instant toInstant(LocalDateTime value) {
        return value == null ? null : value.atZone(ZoneId.systemDefault()).toInstant();
    }
}
