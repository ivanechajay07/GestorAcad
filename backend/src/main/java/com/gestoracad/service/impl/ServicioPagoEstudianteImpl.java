package com.gestoracad.service.impl;

import com.gestoracad.audit.AccionAuditoria;
import com.gestoracad.dto.DtoPagoEstudiante;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.PagoEstudiante;
import com.gestoracad.entity.PeriodoAcademico;
import com.gestoracad.exception.ExcepcionApi;
import com.gestoracad.exception.ExcepcionRecursoNoEncontrado;
import com.gestoracad.mapper.MapeadorPagoEstudiante;
import com.gestoracad.repository.RepositorioEstudiante;
import com.gestoracad.repository.RepositorioPagoEstudiante;
import com.gestoracad.repository.RepositorioPeriodoAcademico;
import com.gestoracad.security.UtilidadesSeguridad;
import com.gestoracad.service.ServicioAuditoria;
import com.gestoracad.service.ServicioPagoEstudiante;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Implementación del CRUD de pagos y obligaciones del estudiante.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Service
public class ServicioPagoEstudianteImpl implements ServicioPagoEstudiante {

    private static final String MODULE = "PAGO_ESTUDIANTE";
    private static final String ENTITY = "tb_pagos_estudiante";
    private static final String BASE_ENDPOINT = "/api/v1/payments";
    private static final String STATUS_PENDING = "PENDIENTE";
    private static final String STATUS_PAID = "PAGADO";
    private static final Set<String> ALLOWED_STATUS = Set.of(STATUS_PENDING, STATUS_PAID);

    private final RepositorioPagoEstudiante paymentRepository;
    private final RepositorioEstudiante studentRepository;
    private final RepositorioPeriodoAcademico periodRepository;
    private final MapeadorPagoEstudiante paymentMapper;
    private final ServicioAuditoria auditService;

    public ServicioPagoEstudianteImpl(RepositorioPagoEstudiante paymentRepository,
                                      RepositorioEstudiante studentRepository,
                                      RepositorioPeriodoAcademico periodRepository,
                                      MapeadorPagoEstudiante paymentMapper,
                                      ServicioAuditoria auditService) {
        this.paymentRepository = paymentRepository;
        this.studentRepository = studentRepository;
        this.periodRepository = periodRepository;
        this.paymentMapper = paymentMapper;
        this.auditService = auditService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoPagoEstudiante> listByStudent(Long studentId) {
        return paymentRepository.findByStudentIdAndActiveTrueOrderByDueDateAsc(studentId)
                .stream()
                .map(paymentMapper::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public DtoPagoEstudiante create(DtoPagoEstudiante dto, String clientIp, String userAgent) {
        if (dto == null) {
            throw new ExcepcionApi("Los datos del pago son obligatorios");
        }
        if (dto.getStudentId() == null) {
            throw new ExcepcionApi("El estudiante es obligatorio");
        }
        Estudiante student = activeStudent(dto.getStudentId());
        ValidatedPayment validated = validate(dto);

        PagoEstudiante entity = new PagoEstudiante();
        entity.setStudent(student);
        entity.setPeriod(resolvePeriod(dto, null));
        applyValidated(entity, validated);
        entity.setActive(true);
        entity.setDeletedAt(null);

        PagoEstudiante saved = paymentRepository.save(entity);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.CREATE, MODULE,
                "Pago registrado: " + saved.getConcept() + " · " + saved.getAmount()
                        + " (" + student.getCode() + ")",
                BASE_ENDPOINT, "POST", clientIp, "SUCCESS", userAgent, ENTITY, saved.getId());

        return paymentMapper.toDto(saved);
    }

    @Override
    @Transactional
    public DtoPagoEstudiante update(Long id, DtoPagoEstudiante dto, String clientIp, String userAgent) {
        PagoEstudiante entity = paymentRepository.findById(id)
                .filter(PagoEstudiante::isActive)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Pago", "id", id));
        if (dto == null) {
            throw new ExcepcionApi("Los datos del pago son obligatorios");
        }

        Long studentId = dto.getStudentId() != null
                ? dto.getStudentId()
                : (entity.getStudent() == null ? null : entity.getStudent().getId());
        if (studentId == null) {
            throw new ExcepcionApi("El estudiante es obligatorio");
        }
        Estudiante student = activeStudent(studentId);
        ValidatedPayment validated = validate(dto);

        entity.setStudent(student);
        entity.setPeriod(resolvePeriod(dto, entity.getPeriod()));
        applyValidated(entity, validated);
        entity.setActive(true);
        entity.setDeletedAt(null);

        PagoEstudiante saved = paymentRepository.save(entity);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.UPDATE, MODULE,
                "Pago actualizado: " + saved.getConcept() + " · " + saved.getAmount()
                        + " (" + student.getCode() + ")",
                BASE_ENDPOINT + "/" + id, "PUT", clientIp, "SUCCESS", userAgent, ENTITY, id);

        return paymentMapper.toDto(saved);
    }

    @Override
    @Transactional
    public void delete(Long id, String clientIp, String userAgent) {
        PagoEstudiante entity = paymentRepository.findById(id)
                .filter(PagoEstudiante::isActive)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Pago", "id", id));

        entity.setActive(false);
        entity.setDeletedAt(LocalDateTime.now());
        paymentRepository.save(entity);

        auditService.log(UtilidadesSeguridad.getCurrentUsername(), AccionAuditoria.DELETE, MODULE,
                "Pago desactivado: " + entity.getConcept() + " · " + entity.getAmount(),
                BASE_ENDPOINT + "/" + id, "DELETE", clientIp, "SUCCESS", userAgent, ENTITY, id);
    }

    private Estudiante activeStudent(Long studentId) {
        Estudiante student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Estudiante", "id", studentId));
        if (!student.isActive()) {
            throw new ExcepcionApi("El estudiante con id " + studentId
                    + " está desactivado y no admite pagos");
        }
        return student;
    }

    private ValidatedPayment validate(DtoPagoEstudiante dto) {
        String concept = normalize(dto.getConcept());
        if (!StringUtils.hasText(concept)) {
            throw new ExcepcionApi("El concepto del pago es obligatorio");
        }
        if (concept.length() > 150) {
            throw new ExcepcionApi("El concepto del pago no puede exceder 150 caracteres");
        }
        if (dto.getAmount() == null || dto.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ExcepcionApi("El monto del pago debe ser mayor a cero");
        }
        if (dto.getDueDate() == null) {
            throw new ExcepcionApi("La fecha de vencimiento es obligatoria");
        }

        String status = StringUtils.hasText(dto.getStatus())
                ? dto.getStatus().trim().toUpperCase()
                : STATUS_PENDING;
        if (!ALLOWED_STATUS.contains(status)) {
            throw new ExcepcionApi("Estado de pago inválido: " + dto.getStatus()
                    + ". Valores permitidos: PENDIENTE, PAGADO");
        }

        String method = STATUS_PAID.equals(status) ? normalize(dto.getMethod()) : null;
        String reference = STATUS_PAID.equals(status) ? normalize(dto.getReference()) : null;
        if (method != null && method.length() > 50) {
            throw new ExcepcionApi("El método de pago no puede exceder 50 caracteres");
        }
        if (reference != null && reference.length() > 100) {
            throw new ExcepcionApi("La referencia del pago no puede exceder 100 caracteres");
        }

        return new ValidatedPayment(concept, dto.getAmount(), dto.getDueDate(), status, method, reference);
    }

    private void applyValidated(PagoEstudiante entity, ValidatedPayment validated) {
        entity.setConcept(validated.concept());
        entity.setAmount(validated.amount());
        entity.setDueDate(validated.dueDate());
        entity.setStatus(validated.status());
        entity.setPaidAt(STATUS_PAID.equals(validated.status()) ? LocalDateTime.now() : null);
        entity.setMethod(validated.method());
        entity.setReference(validated.reference());
    }

    private PeriodoAcademico resolvePeriod(DtoPagoEstudiante dto, PeriodoAcademico current) {
        if (dto.getPeriodId() != null) {
            return periodRepository.findById(dto.getPeriodId())
                    .orElseThrow(() -> new ExcepcionRecursoNoEncontrado(
                            "Periodo académico", "id", dto.getPeriodId()));
        }
        if (StringUtils.hasText(dto.getPeriodCode())) {
            String code = dto.getPeriodCode().trim();
            return periodRepository.findByCode(code)
                    .orElseThrow(() -> new ExcepcionRecursoNoEncontrado(
                            "Periodo académico", "codigo", code));
        }
        if (current != null) {
            return current;
        }
        return periodRepository.findFirstByCurrentTrueAndActiveTrue().orElse(null);
    }

    private String normalize(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }

    private record ValidatedPayment(String concept,
                                    BigDecimal amount,
                                    java.time.LocalDate dueDate,
                                    String status,
                                    String method,
                                    String reference) {
    }
}
