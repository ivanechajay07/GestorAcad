package com.gestoracad.service;

import com.gestoracad.entity.ActaDetalle;
import com.gestoracad.entity.Carrera;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.PlanEstudio;
import com.gestoracad.repository.RepositorioActaDetalle;
import com.gestoracad.repository.RepositorioEstudiante;
import com.gestoracad.repository.RepositorioPlanCurso;
import com.gestoracad.repository.RepositorioPlanEstudio;
import com.gestoracad.service.impl.ServicioExpedienteAcademicoImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias del cálculo del expediente académico a partir de actas
 * cerradas.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@ExtendWith(MockitoExtension.class)
class ServicioExpedienteAcademicoTest {

    @Mock private RepositorioEstudiante studentRepository;
    @Mock private RepositorioActaDetalle actaDetailRepository;
    @Mock private RepositorioPlanEstudio planRepository;
    @Mock private RepositorioPlanCurso planCourseRepository;

    private ServicioExpedienteAcademicoImpl service;

    @BeforeEach
    void setUp() {
        service = new ServicioExpedienteAcademicoImpl(studentRepository, actaDetailRepository,
                planRepository, planCourseRepository);
    }

    private Estudiante student(Long id, String condition) {
        Estudiante student = new Estudiante();
        student.setId(id);
        student.setCode("2023-000" + id);
        student.setFirstName("Estudiante");
        student.setLastName("Prueba");
        student.setApprovedCredits(0);
        student.setWeightedAverage(BigDecimal.ZERO);
        student.setCondition(condition);
        student.setActive(true);
        return student;
    }

    private ActaDetalle detail(int credits, String average, boolean approved) {
        ActaDetalle detail = new ActaDetalle();
        detail.setCredits(credits);
        detail.setAverage(new BigDecimal(average));
        detail.setApproved(approved);
        detail.setActive(true);
        return detail;
    }

    private void withPlan(Estudiante student, long totalCourses, long approvedCourses) {
        Carrera career = new Carrera();
        career.setId(7L);
        student.setCareer(career);

        PlanEstudio plan = new PlanEstudio();
        plan.setId(11L);
        when(planRepository.findFirstByCareerIdAndActiveTrueOrderByIdDesc(7L)).thenReturn(Optional.of(plan));
        when(planCourseRepository.countByPlanIdAndActiveTrue(11L)).thenReturn(totalCourses);
        if (totalCourses > 0) {
            when(planCourseRepository.countApprovedCoursesByStudentAndPlan(student.getId(), 11L))
                    .thenReturn(approvedCourses);
        }
    }

    @Test
    @DisplayName("Pondera dos actas cerradas por los créditos del curso")
    void calculatesWeightedAverageFromTwoClosedActs() {
        Estudiante student = student(1L, "REGULAR");
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(actaDetailRepository.findActiveClosedByStudentId(1L)).thenReturn(List.of(
                detail(4, "15.00", true),
                detail(2, "18.00", true)));

        service.recalcularEstudiante(1L);

        assertEquals(6, student.getApprovedCredits());
        assertEquals(new BigDecimal("16.00"), student.getWeightedAverage());
        assertEquals("REGULAR", student.getCondition());
        verify(studentRepository).save(student);
    }

    @Test
    @DisplayName("Recalcular dos veces no duplica créditos")
    void doesNotDuplicateCreditsWhenRecalculatedTwice() {
        Estudiante student = student(1L, "REGULAR");
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(actaDetailRepository.findActiveClosedByStudentId(1L)).thenReturn(List.of(
                detail(4, "15.00", true),
                detail(2, "18.00", true)));

        service.recalcularEstudiante(1L);
        service.recalcularEstudiante(1L);

        assertEquals(6, student.getApprovedCredits());
        assertEquals(new BigDecimal("16.00"), student.getWeightedAverage());
        verify(studentRepository, times(1)).save(student);
    }

    @Test
    @DisplayName("Reabrir un acta recalcula con las actas cerradas restantes")
    void recalculatesFromRemainingClosedActsAfterReopen() {
        Estudiante student = student(1L, "REGULAR");
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(actaDetailRepository.findActiveClosedByStudentId(1L)).thenReturn(
                List.of(detail(4, "15.00", true), detail(2, "18.00", true)),
                List.of(detail(4, "15.00", true)));

        service.recalcularEstudiante(1L);
        service.recalcularEstudiante(1L);

        assertEquals(4, student.getApprovedCredits());
        assertEquals(new BigDecimal("15.00"), student.getWeightedAverage());
        verify(studentRepository, times(2)).save(student);
    }

    @Test
    @DisplayName("Sin actas cerradas el expediente queda en cero")
    void resetsExpedientToZeroWithoutClosedActs() {
        Estudiante student = student(1L, "OBSERVADO");
        student.setApprovedCredits(15);
        student.setWeightedAverage(new BigDecimal("17.50"));
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(actaDetailRepository.findActiveClosedByStudentId(1L)).thenReturn(List.of());

        service.recalcularEstudiante(1L);

        assertEquals(0, student.getApprovedCredits());
        assertEquals(new BigDecimal("0.00"), student.getWeightedAverage());
        assertEquals("OBSERVADO", student.getCondition());
        verify(studentRepository).save(student);
    }

    @Test
    @DisplayName("Marca EGRESADO solo cuando todos los cursos del plan están aprobados")
    void marksStudentAsGraduatedWhenAllPlanCoursesAreApproved() {
        Estudiante student = student(1L, "REGULAR");
        withPlan(student, 2, 2);
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(actaDetailRepository.findActiveClosedByStudentId(1L))
                .thenReturn(List.of(detail(4, "15.00", true), detail(2, "18.00", true)));

        service.recalcularEstudiante(1L);

        assertEquals(6, student.getApprovedCredits());
        assertEquals("EGRESADO", student.getCondition());
    }

    @Test
    @DisplayName("No promueve por suma de créditos si el plan está incompleto")
    void doesNotGraduateWithIncompletePlanDespiteCredits() {
        Estudiante student = student(1L, "REGULAR");
        withPlan(student, 3, 2);
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(actaDetailRepository.findActiveClosedByStudentId(1L))
                .thenReturn(List.of(detail(30, "15.00", true), detail(30, "16.00", true),
                        detail(20, "17.00", true)));

        service.recalcularEstudiante(1L);

        assertEquals(80, student.getApprovedCredits());
        assertEquals("REGULAR", student.getCondition());
    }

    @Test
    @DisplayName("No promueve si el plan no tiene cursos")
    void doesNotGraduateWhenPlanHasNoCourses() {
        Estudiante student = student(1L, "REGULAR");
        withPlan(student, 0, 0);
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(actaDetailRepository.findActiveClosedByStudentId(1L))
                .thenReturn(List.of(detail(20, "15.00", true)));

        service.recalcularEstudiante(1L);

        assertEquals("REGULAR", student.getCondition());
    }

    @Test
    @DisplayName("No promueve sin detalles de actas cerradas")
    void doesNotGraduateWithoutClosedDetails() {
        Estudiante student = student(1L, "REGULAR");
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(actaDetailRepository.findActiveClosedByStudentId(1L)).thenReturn(List.of());

        service.recalcularEstudiante(1L);

        assertEquals("REGULAR", student.getCondition());
        verify(planRepository, never()).findFirstByCareerIdAndActiveTrueOrderByIdDesc(7L);
    }

    @Test
    @DisplayName("Degrada EGRESADO a REGULAR si ya no tiene todos los cursos aprobados")
    void downgradesGraduatedWhenPlanIsNoLongerCovered() {
        Estudiante student = student(1L, "EGRESADO");
        withPlan(student, 2, 1);
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(actaDetailRepository.findActiveClosedByStudentId(1L))
                .thenReturn(List.of(detail(10, "14.00", true)));

        service.recalcularEstudiante(1L);

        assertEquals(10, student.getApprovedCredits());
        assertEquals("REGULAR", student.getCondition());
    }

    @Test
    @DisplayName("Preserva condiciones manuales distintas de EGRESADO")
    void preservesManualConditionWhenPlanIsNotCovered() {
        Estudiante student = student(1L, "TERCIO_SUPERIOR");
        withPlan(student, 2, 1);
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(actaDetailRepository.findActiveClosedByStudentId(1L))
                .thenReturn(List.of(detail(10, "14.00", true)));

        service.recalcularEstudiante(1L);

        assertEquals("TERCIO_SUPERIOR", student.getCondition());
    }

    @Test
    @DisplayName("Recalcula todos los estudiantes afectados por una sección")
    void recalculatesAllStudentsOfSection() {
        Estudiante approved = student(1L, "REGULAR");
        Estudiante failed = student(2L, "REGULAR");
        when(actaDetailRepository.findStudentIdsBySectionId(3L)).thenReturn(List.of(1L, 2L));
        when(studentRepository.findById(1L)).thenReturn(Optional.of(approved));
        when(studentRepository.findById(2L)).thenReturn(Optional.of(failed));
        when(actaDetailRepository.findActiveClosedByStudentId(1L))
                .thenReturn(List.of(detail(4, "15.00", true)));
        when(actaDetailRepository.findActiveClosedByStudentId(2L))
                .thenReturn(List.of(detail(3, "09.00", false)));

        service.recalcularPorSeccion(3L);

        assertEquals(4, approved.getApprovedCredits());
        assertEquals(new BigDecimal("15.00"), approved.getWeightedAverage());
        assertEquals(0, failed.getApprovedCredits());
        assertEquals(new BigDecimal("9.00"), failed.getWeightedAverage());
        verify(studentRepository).save(approved);
        verify(studentRepository).save(failed);
    }

    @Test
    @DisplayName("Ignora estudiantes inexistentes sin fallar")
    void ignoresMissingStudent() {
        when(studentRepository.findById(99L)).thenReturn(Optional.empty());

        service.recalcularEstudiante(99L);

        verify(studentRepository, never()).save(org.mockito.ArgumentMatchers.any(Estudiante.class));
        verify(actaDetailRepository, never()).findActiveClosedByStudentId(99L);
    }
}
