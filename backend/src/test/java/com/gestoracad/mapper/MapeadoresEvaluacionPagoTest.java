package com.gestoracad.mapper;

import com.gestoracad.dto.DtoEvaluacionDocente;
import com.gestoracad.dto.DtoPagoEstudiante;
import com.gestoracad.entity.Curso;
import com.gestoracad.entity.Docente;
import com.gestoracad.entity.EvaluacionDocente;
import com.gestoracad.entity.PagoEstudiante;
import com.gestoracad.entity.PeriodoAcademico;
import com.gestoracad.entity.Seccion;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class MapeadoresEvaluacionPagoTest {

    private final MapeadorEvaluacionDocente evaluationMapper = new MapeadorEvaluacionDocente();
    private final MapeadorPagoEstudiante paymentMapper = new MapeadorPagoEstudiante();

    @Test
    @DisplayName("Debe mapear la evaluación docente con su sección y docente")
    void mapsTeacherEvaluation() {
        PeriodoAcademico period = new PeriodoAcademico();
        period.setCode("2026-II");
        Curso course = new Curso();
        course.setCode("MAT-101");
        course.setName("Matemática I");
        Docente teacher = new Docente();
        teacher.setFirstName("Carlos");
        teacher.setLastName("Santana");
        Seccion section = new Seccion();
        section.setId(1L);
        section.setCode("A");
        section.setPeriod(period);
        section.setCourse(course);
        section.setTeacher(teacher);

        EvaluacionDocente evaluation = new EvaluacionDocente();
        evaluation.setId(5L);
        evaluation.setSection(section);
        evaluation.setTeacher(teacher);
        evaluation.setClarity(5);
        evaluation.setMastery(4);
        evaluation.setMethodology(4);
        evaluation.setTreatment(5);
        evaluation.setPunctuality(3);
        evaluation.setAverage(new BigDecimal("4.20"));
        evaluation.setComment("Buen curso");

        DtoEvaluacionDocente dto = evaluationMapper.toDto(evaluation);

        assertThat(dto.getSectionId()).isEqualTo(1L);
        assertThat(dto.getCourseCode()).isEqualTo("MAT-101");
        assertThat(dto.getTeacherName()).isEqualTo("Carlos Santana");
        assertThat(dto.getAverage()).isEqualByComparingTo("4.20");
        assertThat(dto.getComment()).isEqualTo("Buen curso");
    }

    @Test
    @DisplayName("Debe marcar como vencido un pago pendiente con fecha pasada")
    void mapsOverduePayment() {
        PeriodoAcademico period = new PeriodoAcademico();
        period.setCode("2026-II");
        PagoEstudiante payment = new PagoEstudiante();
        payment.setId(7L);
        payment.setPeriod(period);
        payment.setConcept("Pensión noviembre 2026");
        payment.setAmount(new BigDecimal("450.00"));
        payment.setDueDate(LocalDate.now().minusDays(1));
        payment.setStatus("PENDIENTE");

        DtoPagoEstudiante dto = paymentMapper.toDto(payment);

        assertThat(dto.getConcept()).isEqualTo("Pensión noviembre 2026");
        assertThat(dto.getAmount()).isEqualByComparingTo("450.00");
        assertThat(dto.isOverdue()).isTrue();
        assertThat(dto.getPeriodCode()).isEqualTo("2026-II");
    }
}
