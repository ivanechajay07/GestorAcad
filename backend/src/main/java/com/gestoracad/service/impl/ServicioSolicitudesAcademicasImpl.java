package com.gestoracad.service.impl;

import com.gestoracad.audit.AccionAuditoria;
import com.gestoracad.dto.DtoResolucionSolicitud;
import com.gestoracad.dto.DtoSolicitudAcademica;
import com.gestoracad.dto.DtoSolicitudRequest;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.Matricula;
import com.gestoracad.entity.PeriodoAcademico;
import com.gestoracad.entity.Seccion;
import com.gestoracad.entity.SolicitudAcademica;
import com.gestoracad.entity.Usuario;
import com.gestoracad.exception.ExcepcionApi;
import com.gestoracad.exception.ExcepcionRecursoNoEncontrado;
import com.gestoracad.mapper.MapeadorSolicitudAcademica;
import com.gestoracad.repository.RepositorioEstudiante;
import com.gestoracad.repository.RepositorioMatricula;
import com.gestoracad.repository.RepositorioSeccion;
import com.gestoracad.repository.RepositorioSolicitudAcademica;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.security.UtilidadesSeguridad;
import com.gestoracad.service.ServicioAuditoria;
import com.gestoracad.service.ServicioNotificacion;
import com.gestoracad.service.ServicioSolicitudesAcademicas;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Implementación de trámites académicos con validación de propiedad.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Service
public class ServicioSolicitudesAcademicasImpl implements ServicioSolicitudesAcademicas {

    private static final String MODULE = "SOLICITUDES";
    private static final String MODULE_ENROLLMENT = "MATRICULA";
    private static final String ENTITY_ENROLLMENT = "tb_matriculas";
    private static final String STATUS_APPROVED = "APROBADA";
    private static final String STATUS_WITHDRAWN = "RETIRADO";
    private static final String ENROLLMENT_RESERVED = "RESERVA";
    private static final String ENROLLMENT_SUSPENDED = "SUSPENDIDO";
    private static final int OBSERVATION_MAX_LENGTH = 255;
    private static final int RESPONSE_MAX_LENGTH = 1000;

    private final RepositorioUsuario userRepository;
    private final RepositorioEstudiante studentRepository;
    private final RepositorioMatricula enrollmentRepository;
    private final RepositorioSeccion sectionRepository;
    private final RepositorioSolicitudAcademica requestRepository;
    private final MapeadorSolicitudAcademica requestMapper;
    private final ServicioAuditoria auditService;
    private final ServicioNotificacion notificationService;

    public ServicioSolicitudesAcademicasImpl(RepositorioUsuario userRepository,
                                             RepositorioEstudiante studentRepository,
                                             RepositorioMatricula enrollmentRepository,
                                             RepositorioSeccion sectionRepository,
                                             RepositorioSolicitudAcademica requestRepository,
                                             MapeadorSolicitudAcademica requestMapper,
                                             ServicioAuditoria auditService,
                                             ServicioNotificacion notificationService) {
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.sectionRepository = sectionRepository;
        this.requestRepository = requestRepository;
        this.requestMapper = requestMapper;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoSolicitudAcademica> getStudentRequests() {
        Estudiante student = currentStudent();
        return requestRepository.findByStudentIdAndActiveTrueOrderByCreatedAtDesc(student.getId())
                .stream()
                .map(requestMapper::toDto)
                .toList();
    }

    @Override
    @Transactional
    public DtoSolicitudAcademica create(DtoSolicitudRequest dto, String clientIp, String userAgent) {
        Estudiante student = currentStudent();
        String type = dto.getType().toUpperCase();

        Seccion section = null;
        if (dto.getSectionId() != null) {
            section = sectionRepository.findById(dto.getSectionId())
                    .orElseThrow(() -> new ExcepcionRecursoNoEncontrado(
                            "Sección", "id", dto.getSectionId()));
            Long sectionId = section.getId();
            boolean enrolled = enrollmentRepository.findActiveBySectionId(sectionId)
                    .stream()
                    .map(Matricula::getStudent)
                    .anyMatch(item -> item.getId().equals(student.getId()));
            if (!enrolled) {
                throw new ExcepcionApi("No estás matriculado en la sección seleccionada");
            }
        }
        if (!"OTRO".equals(type) && section == null) {
            throw new ExcepcionApi("Selecciona el curso relacionado con la solicitud");
        }

        SolicitudAcademica request = new SolicitudAcademica();
        request.setStudent(student);
        request.setSection(section);
        request.setType(type);
        request.setReason(dto.getReason().trim());
        request.setStatus("PENDIENTE");
        request.setActive(true);
        SolicitudAcademica saved = requestRepository.save(request);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.CREATE, "SOLICITUDES",
                "Solicitud creada: " + type + " (" + student.getCode() + ")",
                "/api/v1/portal/student/requests", "POST", clientIp, "SUCCESS", userAgent,
                "tb_solicitudes_academicas", saved.getId());

        return requestMapper.toDto(saved);
    }

    @Override
    @Transactional
    public DtoSolicitudAcademica cancel(Long requestId, String clientIp, String userAgent) {
        Estudiante student = currentStudent();
        SolicitudAcademica request = ownedRequest(requestId, student.getId());
        if (!"PENDIENTE".equals(request.getStatus())) {
            throw new ExcepcionApi("Solo puedes cancelar solicitudes pendientes");
        }

        request.setStatus("CANCELADA");
        request.setResponse("Cancelada por el estudiante");
        request.setResolvedBy(UtilidadesSeguridad.getCurrentUsername());
        request.setResolvedAt(LocalDateTime.now());
        SolicitudAcademica saved = requestRepository.save(request);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.UPDATE, "SOLICITUDES",
                "Solicitud cancelada por el estudiante: " + request.getType(),
                "/api/v1/portal/student/requests/" + requestId + "/cancel", "PUT",
                clientIp, "SUCCESS", userAgent, "tb_solicitudes_academicas", requestId);

        return requestMapper.toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoSolicitudAcademica> getAll(String status) {
        List<SolicitudAcademica> requests = status == null || status.isBlank()
                ? requestRepository.findAllByActiveTrueOrderByCreatedAtDesc()
                : requestRepository.findByStatusAndActiveTrueOrderByCreatedAtDesc(status.toUpperCase());
        return requests.stream()
                .map(requestMapper::toDto)
                .toList();
    }

    @Override
    @Transactional
    public DtoSolicitudAcademica resolve(Long requestId, DtoResolucionSolicitud dto,
                                         String clientIp, String userAgent) {
        SolicitudAcademica request = requestRepository.findById(requestId)
                .filter(SolicitudAcademica::isActive)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado(
                        "Solicitud", "id", requestId));
        if (!"PENDIENTE".equals(request.getStatus())) {
            throw new ExcepcionApi("La solicitud ya fue resuelta");
        }

        String status = dto.getStatus().toUpperCase();
        String response = trimToNull(dto.getResponse());
        if ("RECHAZADA".equals(status) && response == null) {
            throw new ExcepcionApi("Indica el motivo del rechazo para el estudiante");
        }
        if (STATUS_APPROVED.equals(status)) {
            response = applyApprovedEffect(request, dto, clientIp, userAgent, response);
        }

        request.setStatus(status);
        request.setResponse(response);
        request.setResolvedBy(UtilidadesSeguridad.getCurrentUsername());
        request.setResolvedAt(LocalDateTime.now());
        SolicitudAcademica saved = requestRepository.save(request);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.UPDATE, "SOLICITUDES",
                "Solicitud " + status.toLowerCase() + ": " + request.getType()
                        + " (" + request.getStudent().getCode() + ")",
                "/api/v1/requests/" + requestId, "PUT", clientIp, "SUCCESS", userAgent,
                "tb_solicitudes_academicas", requestId);

        notificationService.notificarEstudiante(request.getStudent(), "SOLICITUD",
                "Solicitud " + ("APROBADA".equals(status) ? "aprobada" : "rechazada"),
                response == null ? "Revisa el estado de tu solicitud en el portal." : response,
                "/my-progress?view=servicios");

        return requestMapper.toDto(saved);
    }

    /**
     * Ejecuta el efecto académico de una solicitud aprobada dentro de la misma transacción.
     * Devuelve la respuesta final para el estudiante, conservando la respuesta manual.
     */
    private String applyApprovedEffect(SolicitudAcademica request, DtoResolucionSolicitud dto,
                                       String clientIp, String userAgent, String response) {
        if ("RETIRO_CURSO".equals(request.getType())) {
            applyCourseWithdrawal(request, clientIp, userAgent);
            return appendEffectMessage(response, "Matrícula retirada");
        }
        if ("CAMBIO_SECCION".equals(request.getType())) {
            applySectionChange(request, dto, clientIp, userAgent);
            return appendEffectMessage(response, "Matrícula actualizada");
        }
        return response;
    }

    private void applyCourseWithdrawal(SolicitudAcademica request, String clientIp, String userAgent) {
        Seccion currentSection = requireRequestSection(request);
        Matricula currentEnrollment = activeEnrollment(request.getStudent().getId(), currentSection.getId());
        if (currentEnrollment == null) {
            throw new ExcepcionApi("No se encontró una matrícula activa para el curso solicitado");
        }

        withdrawEnrollment(currentEnrollment,
                "Retiro aprobado: " + request.getReason());
        refreshAfterWithdrawal(request.getStudent(), currentSection.getPeriod());

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.UPDATE,
                MODULE_ENROLLMENT,
                "Matrícula retirada por solicitud aprobada: " + request.getStudent().getCode()
                        + " - " + sectionLabel(currentSection),
                "/api/v1/requests/" + request.getId(), "PUT", clientIp, "SUCCESS", userAgent,
                ENTITY_ENROLLMENT, currentEnrollment.getId());
    }

    private void applySectionChange(SolicitudAcademica request, DtoResolucionSolicitud dto,
                                    String clientIp, String userAgent) {
        if (dto.getTargetSectionId() == null) {
            throw new ExcepcionApi("Selecciona la sección destino para aprobar el cambio");
        }

        Seccion currentSection = requireRequestSection(request);
        Seccion targetSection = sectionRepository.findById(dto.getTargetSectionId())
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado(
                        "Sección destino", "id", dto.getTargetSectionId()));
        validateTargetSection(currentSection, targetSection);

        long enrolled = enrollmentRepository.countActiveBySectionId(targetSection.getId());
        if (enrolled >= targetSection.getCapacity()) {
            throw new ExcepcionApi("La sección destino no tiene cupo disponible ("
                    + enrolled + "/" + targetSection.getCapacity() + ")");
        }

        Long studentId = request.getStudent().getId();
        Matricula targetEnrollment = enrollmentRepository
                .findByStudentIdAndSectionId(studentId, targetSection.getId())
                .orElse(null);
        if (targetEnrollment != null && targetEnrollment.isActive()) {
            throw new ExcepcionApi("El estudiante ya tiene una matrícula activa en la sección destino");
        }

        Matricula currentEnrollment = activeEnrollment(studentId, currentSection.getId());
        if (currentEnrollment == null) {
            throw new ExcepcionApi("No se encontró una matrícula activa para el curso solicitado");
        }

        withdrawEnrollment(currentEnrollment, "Cambio de sección aprobado");

        Matricula newEnrollment = targetEnrollment != null ? targetEnrollment : new Matricula();
        newEnrollment.setStudent(request.getStudent());
        newEnrollment.setSection(targetSection);
        newEnrollment.setEnrollmentDate(LocalDate.now());
        newEnrollment.setStatus("MATRICULADO");
        newEnrollment.setObservation(truncate(
                "Cambio de sección aprobado desde " + currentSection.getCode(),
                OBSERVATION_MAX_LENGTH));
        newEnrollment.setActive(true);
        newEnrollment.setDeletedAt(null);
        Matricula savedEnrollment = enrollmentRepository.save(newEnrollment);

        request.setTargetSection(targetSection);
        markStudentEnrolled(request.getStudent());

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.UPDATE,
                MODULE_ENROLLMENT,
                "Cambio de sección aplicado: " + request.getStudent().getCode() + " de "
                        + sectionLabel(currentSection) + " a " + sectionLabel(targetSection),
                "/api/v1/requests/" + request.getId(), "PUT", clientIp, "SUCCESS", userAgent,
                ENTITY_ENROLLMENT, savedEnrollment.getId());
    }

    private void validateTargetSection(Seccion currentSection, Seccion targetSection) {
        if (!targetSection.isActive()) {
            throw new ExcepcionApi("La sección destino está desactivada");
        }
        if (Objects.equals(targetSection.getId(), currentSection.getId())) {
            throw new ExcepcionApi("La sección destino debe ser diferente a la sección actual");
        }
        boolean sameCourse = currentSection.getCourse() != null && targetSection.getCourse() != null
                && Objects.equals(currentSection.getCourse().getId(), targetSection.getCourse().getId());
        boolean samePeriod = currentSection.getPeriod() != null && targetSection.getPeriod() != null
                && Objects.equals(currentSection.getPeriod().getId(), targetSection.getPeriod().getId());
        if (!sameCourse || !samePeriod) {
            throw new ExcepcionApi("La sección destino debe pertenecer al mismo curso y periodo");
        }
    }

    private Seccion requireRequestSection(SolicitudAcademica request) {
        if (request.getSection() == null) {
            throw new ExcepcionApi("La solicitud no tiene un curso relacionado");
        }
        return request.getSection();
    }

    private Matricula activeEnrollment(Long studentId, Long sectionId) {
        return enrollmentRepository.findByStudentIdAndSectionId(studentId, sectionId)
                .filter(Matricula::isActive)
                .orElse(null);
    }

    private void withdrawEnrollment(Matricula enrollment, String observation) {
        enrollment.setStatus(STATUS_WITHDRAWN);
        enrollment.setActive(false);
        enrollment.setDeletedAt(LocalDateTime.now());
        enrollment.setObservation(truncate(observation, OBSERVATION_MAX_LENGTH));
        enrollmentRepository.save(enrollment);
    }

    /**
     * Tras un retiro, la ficha queda PENDIENTE si no conserva matrículas activas en el periodo.
     */
    private void refreshAfterWithdrawal(Estudiante student, PeriodoAcademico period) {
        if (student == null || period == null) {
            return;
        }
        long activeEnrollments = enrollmentRepository
                .countActiveByStudentIdAndPeriodId(student.getId(), period.getId());
        updateStudentEnrollmentStatus(student,
                activeEnrollments > 0 ? "MATRICULADO" : "PENDIENTE");
    }

    /**
     * Tras un cambio de sección el estudiante conserva una matrícula activa en el destino.
     */
    private void markStudentEnrolled(Estudiante student) {
        updateStudentEnrollmentStatus(student, "MATRICULADO");
    }

    /**
     * Solo alterna entre MATRICULADO y PENDIENTE; preserva RESERVA y SUSPENDIDO.
     */
    private void updateStudentEnrollmentStatus(Estudiante student, String expectedStatus) {
        if (student == null) {
            return;
        }
        String currentStatus = student.getEnrollmentStatus();
        if (ENROLLMENT_RESERVED.equals(currentStatus) || ENROLLMENT_SUSPENDED.equals(currentStatus)) {
            return;
        }
        if (!expectedStatus.equals(currentStatus)) {
            student.setEnrollmentStatus(expectedStatus);
            studentRepository.save(student);
        }
    }

    private String appendEffectMessage(String response, String effect) {
        if (response == null) {
            return effect;
        }
        if (response.toLowerCase(Locale.ROOT).contains(effect.toLowerCase(Locale.ROOT))) {
            return response;
        }
        return truncate(response + " " + effect, RESPONSE_MAX_LENGTH);
    }

    private String sectionLabel(Seccion section) {
        if (section == null) {
            return "";
        }
        if (section.getCourse() == null) {
            return section.getCode();
        }
        return section.getCourse().getCode() + "-" + section.getCode();
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }

    private SolicitudAcademica ownedRequest(Long requestId, Long studentId) {
        SolicitudAcademica request = requestRepository.findById(requestId)
                .filter(SolicitudAcademica::isActive)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado(
                        "Solicitud", "id", requestId));
        if (!request.getStudent().getId().equals(studentId)) {
            throw new ExcepcionRecursoNoEncontrado("Solicitud", "id", requestId);
        }
        return request;
    }

    private Estudiante currentStudent() {
        String username = UtilidadesSeguridad.getCurrentUsername();
        Usuario user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Usuario", "username", username));
        Estudiante student = studentRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado(
                        "Ficha de estudiante", "usuario", username));
        if (!student.isActive()) {
            throw new ExcepcionApi(
                    "Tu ficha de estudiante está desactivada. Contacta a la administración.",
                    org.springframework.http.HttpStatus.FORBIDDEN);
        }
        return student;
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
