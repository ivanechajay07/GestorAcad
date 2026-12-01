package com.gestoracad.service;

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
import com.gestoracad.service.impl.ServicioPagoEstudianteImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias del CRUD administrativo de pagos del estudiante.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@ExtendWith(MockitoExtension.class)
class ServicioPagoEstudianteTest {

    @Mock private RepositorioPagoEstudiante paymentRepository;
    @Mock private RepositorioEstudiante studentRepository;
    @Mock private RepositorioPeriodoAcademico periodRepository;
    @Mock private ServicioAuditoria auditService;

    private final MapeadorPagoEstudiante paymentMapper = new MapeadorPagoEstudiante();
    private ServicioPagoEstudianteImpl service;

    @BeforeEach
    void setUp() {
        service = new ServicioPagoEstudianteImpl(paymentRepository, studentRepository, periodRepository,
                paymentMapper, auditService);
    }

    private Estudiante student(boolean active) {
        Estudiante student = new Estudiante();
        student.setId(1L);
        student.setCode("2023-010482");
        student.setFirstName("Lucía");
        student.setLastName("Vega");
        student.setActive(active);
        return student;
    }

    private PeriodoAcademico period() {
        PeriodoAcademico period = new PeriodoAcademico();
        period.setId(2L);
        period.setCode("2026-II");
        period.setName("Periodo 2026-II");
        period.setStartDate(LocalDate.of(2026, 8, 10));
        period.setEndDate(LocalDate.of(2026, 12, 20));
        period.setCurrent(true);
        period.setActive(true);
        return period;
    }

    private DtoPagoEstudiante dto(String status) {
        DtoPagoEstudiante dto = new DtoPagoEstudiante();
        dto.setStudentId(1L);
        dto.setConcept("Pensión noviembre 2026");
        dto.setAmount(new BigDecimal("450.00"));
        dto.setDueDate(LocalDate.of(2026, 11, 15));
        dto.setStatus(status);
        return dto;
    }

    private void savedPaymentWithId(Long id) {
        when(paymentRepository.save(any(PagoEstudiante.class))).thenAnswer(invocation -> {
            PagoEstudiante payment = invocation.getArgument(0);
            payment.setId(id);
            return payment;
        });
    }

    @Test
    @DisplayName("Registra un pago PENDIENTE usando el periodo vigente")
    void createsPendingPaymentWithCurrentPeriod() {
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student(true)));
        when(periodRepository.findFirstByCurrentTrueAndActiveTrue()).thenReturn(Optional.of(period()));
        savedPaymentWithId(99L);

        DtoPagoEstudiante result = service.create(dto(null), "127.0.0.1", "JUnit");

        assertEquals(99L, result.getId());
        assertEquals("PENDIENTE", result.getStatus());
        assertNull(result.getPaidAt());
        assertNull(result.getMethod());
        assertEquals(1L, result.getStudentId());
        assertEquals("2023-010482", result.getStudentCode());
        assertEquals(2L, result.getPeriodId());
        assertEquals("2026-II", result.getPeriodCode());
        verify(auditService).log(anyString(), eq(AccionAuditoria.CREATE), eq("PAGO_ESTUDIANTE"),
                anyString(), eq("/api/v1/payments"), eq("POST"), eq("127.0.0.1"), eq("SUCCESS"),
                eq("JUnit"), eq("tb_pagos_estudiante"), eq(99L));
    }

    @Test
    @DisplayName("Registra un pago PAGADO con fecha de pago y datos de método opcionales")
    void createsPaidPayment() {
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student(true)));
        when(periodRepository.findFirstByCurrentTrueAndActiveTrue()).thenReturn(Optional.of(period()));
        savedPaymentWithId(100L);

        DtoPagoEstudiante dto = dto("pagado");
        dto.setMethod("Transferencia");
        dto.setReference("TRX-001");

        DtoPagoEstudiante result = service.create(dto, "127.0.0.1", "JUnit");

        assertEquals("PAGADO", result.getStatus());
        assertNotNull(result.getPaidAt());
        assertEquals("Transferencia", result.getMethod());
        assertEquals("TRX-001", result.getReference());
    }

    @Test
    @DisplayName("Valida y usa el periodo indicado explícitamente")
    void createsPaymentWithExplicitPeriod() {
        PeriodoAcademico period = period();
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student(true)));
        when(periodRepository.findById(2L)).thenReturn(Optional.of(period));
        savedPaymentWithId(101L);

        DtoPagoEstudiante dto = dto("PENDIENTE");
        dto.setPeriodId(2L);

        DtoPagoEstudiante result = service.create(dto, "127.0.0.1", "JUnit");

        assertEquals(2L, result.getPeriodId());
        verify(periodRepository, never()).findFirstByCurrentTrueAndActiveTrue();
    }

    @Test
    @DisplayName("Actualiza un pago a PAGADO y registra la fecha de pago")
    void updatesPendingPaymentToPaid() {
        PagoEstudiante existing = new PagoEstudiante();
        existing.setId(5L);
        existing.setStudent(student(true));
        existing.setPeriod(period());
        existing.setConcept("Pensión noviembre 2026");
        existing.setAmount(new BigDecimal("450.00"));
        existing.setDueDate(LocalDate.of(2026, 11, 15));
        existing.setStatus("PENDIENTE");
        existing.setActive(true);
        when(paymentRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student(true)));
        when(paymentRepository.save(any(PagoEstudiante.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DtoPagoEstudiante dto = dto("PAGADO");
        dto.setMethod("Efectivo");
        dto.setReference("CAJA-77");

        DtoPagoEstudiante result = service.update(5L, dto, "127.0.0.1", "JUnit");

        assertEquals("PAGADO", result.getStatus());
        assertNotNull(result.getPaidAt());
        assertEquals("Efectivo", result.getMethod());
        assertEquals("CAJA-77", result.getReference());
        assertEquals("2026-II", result.getPeriodCode());
        verify(auditService).log(anyString(), eq(AccionAuditoria.UPDATE), eq("PAGO_ESTUDIANTE"),
                anyString(), eq("/api/v1/payments/5"), eq("PUT"), eq("127.0.0.1"), eq("SUCCESS"),
                eq("JUnit"), eq("tb_pagos_estudiante"), eq(5L));
    }

    @Test
    @DisplayName("Elimina lógicamente un pago")
    void deletesPaymentLogically() {
        PagoEstudiante existing = new PagoEstudiante();
        existing.setId(5L);
        existing.setConcept("Matrícula 2026-II");
        existing.setAmount(new BigDecimal("450.00"));
        existing.setActive(true);
        when(paymentRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(paymentRepository.save(any(PagoEstudiante.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.delete(5L, "127.0.0.1", "JUnit");

        assertFalse(existing.isActive());
        assertNotNull(existing.getDeletedAt());
        verify(paymentRepository).save(existing);
        verify(auditService).log(anyString(), eq(AccionAuditoria.DELETE), eq("PAGO_ESTUDIANTE"),
                anyString(), eq("/api/v1/payments/5"), eq("DELETE"), eq("127.0.0.1"), eq("SUCCESS"),
                eq("JUnit"), eq("tb_pagos_estudiante"), eq(5L));
    }

    @Test
    @DisplayName("Lista solo los pagos activos ordenados por vencimiento")
    void listsActivePaymentsOrderedByDueDate() {
        PagoEstudiante payment = new PagoEstudiante();
        payment.setId(5L);
        payment.setStudent(student(true));
        payment.setPeriod(period());
        payment.setConcept("Pensión noviembre 2026");
        payment.setAmount(new BigDecimal("450.00"));
        payment.setDueDate(LocalDate.now().minusDays(2));
        payment.setStatus("PENDIENTE");
        payment.setActive(true);
        when(paymentRepository.findByStudentIdAndActiveTrueOrderByDueDateAsc(1L))
                .thenReturn(List.of(payment));

        List<DtoPagoEstudiante> result = service.listByStudent(1L);

        assertEquals(1, result.size());
        assertEquals(5L, result.get(0).getId());
        assertEquals(1L, result.get(0).getStudentId());
        assertEquals("2023-010482", result.get(0).getStudentCode());
        assertTrue(result.get(0).isOverdue());
    }

    @Test
    @DisplayName("Rechaza registrar pagos para un estudiante desactivado")
    void rejectsInactiveStudent() {
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student(false)));

        ExcepcionApi error = assertThrows(ExcepcionApi.class,
                () -> service.create(dto("PENDIENTE"), "127.0.0.1", "JUnit"));

        assertTrue(error.getMessage().contains("desactivado"));
        verify(paymentRepository, never()).save(any(PagoEstudiante.class));
    }

    @Test
    @DisplayName("Rechaza pagos sin estudiante, concepto, monto o vencimiento")
    void rejectsMissingRequiredFields() {
        DtoPagoEstudiante withoutStudent = dto("PENDIENTE");
        withoutStudent.setStudentId(null);
        assertThrows(ExcepcionApi.class,
                () -> service.create(withoutStudent, "127.0.0.1", "JUnit"));

        when(studentRepository.findById(1L)).thenReturn(Optional.of(student(true)));

        DtoPagoEstudiante withoutConcept = dto("PENDIENTE");
        withoutConcept.setConcept("  ");
        assertThrows(ExcepcionApi.class,
                () -> service.create(withoutConcept, "127.0.0.1", "JUnit"));

        DtoPagoEstudiante withoutAmount = dto("PENDIENTE");
        withoutAmount.setAmount(BigDecimal.ZERO);
        assertThrows(ExcepcionApi.class,
                () -> service.create(withoutAmount, "127.0.0.1", "JUnit"));

        DtoPagoEstudiante withoutDueDate = dto("PENDIENTE");
        withoutDueDate.setDueDate(null);
        assertThrows(ExcepcionApi.class,
                () -> service.create(withoutDueDate, "127.0.0.1", "JUnit"));

        verify(paymentRepository, never()).save(any(PagoEstudiante.class));
    }

    @Test
    @DisplayName("Rechaza estados de pago no permitidos")
    void rejectsInvalidStatus() {
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student(true)));

        ExcepcionApi error = assertThrows(ExcepcionApi.class,
                () -> service.create(dto("ANULADO"), "127.0.0.1", "JUnit"));

        assertTrue(error.getMessage().contains("Estado de pago inválido"));
        verify(paymentRepository, never()).save(any(PagoEstudiante.class));
    }

    @Test
    @DisplayName("Rechaza un periodo inexistente")
    void rejectsUnknownPeriod() {
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student(true)));
        when(periodRepository.findById(77L)).thenReturn(Optional.empty());

        DtoPagoEstudiante dto = dto("PENDIENTE");
        dto.setPeriodId(77L);

        assertThrows(ExcepcionRecursoNoEncontrado.class,
                () -> service.create(dto, "127.0.0.1", "JUnit"));
        verify(paymentRepository, never()).save(any(PagoEstudiante.class));
    }

    @Test
    @DisplayName("Rechaza actualizar o eliminar un pago inexistente o ya desactivado")
    void rejectsMissingPaymentOnUpdateAndDelete() {
        when(paymentRepository.findById(5L)).thenReturn(Optional.empty());

        assertThrows(ExcepcionRecursoNoEncontrado.class,
                () -> service.update(5L, dto("PENDIENTE"), "127.0.0.1", "JUnit"));
        assertThrows(ExcepcionRecursoNoEncontrado.class,
                () -> service.delete(5L, "127.0.0.1", "JUnit"));
    }

    @Test
    @DisplayName("Un pago PENDIENTE actualizado limpia la fecha de pago")
    void updateToPendingClearsPaidAt() {
        PagoEstudiante existing = new PagoEstudiante();
        existing.setId(5L);
        existing.setStudent(student(true));
        existing.setPeriod(period());
        existing.setConcept("Pensión noviembre 2026");
        existing.setAmount(new BigDecimal("450.00"));
        existing.setDueDate(LocalDate.of(2026, 11, 15));
        existing.setStatus("PAGADO");
        existing.setPaidAt(java.time.LocalDateTime.now());
        existing.setMethod("Transferencia");
        existing.setReference("TRX-001");
        existing.setActive(true);
        when(paymentRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student(true)));
        when(paymentRepository.save(any(PagoEstudiante.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DtoPagoEstudiante result = service.update(5L, dto("PENDIENTE"), "127.0.0.1", "JUnit");

        assertEquals("PENDIENTE", result.getStatus());
        assertNull(result.getPaidAt());
        assertNull(result.getMethod());
        assertNull(result.getReference());
    }
}
