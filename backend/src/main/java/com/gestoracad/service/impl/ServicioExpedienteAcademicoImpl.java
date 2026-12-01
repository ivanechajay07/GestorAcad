package com.gestoracad.service.impl;

import com.gestoracad.entity.ActaDetalle;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.PlanEstudio;
import com.gestoracad.repository.RepositorioActaDetalle;
import com.gestoracad.repository.RepositorioEstudiante;
import com.gestoracad.repository.RepositorioPlanCurso;
import com.gestoracad.repository.RepositorioPlanEstudio;
import com.gestoracad.service.ServicioExpedienteAcademico;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Implementación del expediente académico. El cálculo se realiza siempre desde
 * las actas cerradas, por lo que es idempotente y no acumula créditos por
 * cierres o reaperturas repetidas.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Service
public class ServicioExpedienteAcademicoImpl implements ServicioExpedienteAcademico {

    private static final String CONDICION_EGRESADO = "EGRESADO";
    private static final String CONDICION_REGULAR = "REGULAR";
    private static final BigDecimal CERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final RepositorioEstudiante studentRepository;
    private final RepositorioActaDetalle actaDetailRepository;
    private final RepositorioPlanEstudio planRepository;
    private final RepositorioPlanCurso planCourseRepository;

    public ServicioExpedienteAcademicoImpl(RepositorioEstudiante studentRepository,
                                           RepositorioActaDetalle actaDetailRepository,
                                           RepositorioPlanEstudio planRepository,
                                           RepositorioPlanCurso planCourseRepository) {
        this.studentRepository = studentRepository;
        this.actaDetailRepository = actaDetailRepository;
        this.planRepository = planRepository;
        this.planCourseRepository = planCourseRepository;
    }

    @Override
    @Transactional
    public void recalcularEstudiante(Long studentId) {
        if (studentId == null) {
            return;
        }
        Estudiante student = studentRepository.findById(studentId).orElse(null);
        if (student == null) {
            return;
        }

        List<ActaDetalle> details = actaDetailRepository.findActiveClosedByStudentId(studentId);
        int approvedCredits = 0;
        int weightedCredits = 0;
        BigDecimal weightedSum = BigDecimal.ZERO;

        for (ActaDetalle detail : details) {
            int credits = Math.max(0, detail.getCredits());
            if (detail.isApproved()) {
                approvedCredits += credits;
            }
            weightedCredits += credits;
            BigDecimal average = detail.getAverage() == null ? BigDecimal.ZERO : detail.getAverage();
            weightedSum = weightedSum.add(average.multiply(BigDecimal.valueOf(credits)));
        }

        BigDecimal weightedAverage = weightedCredits > 0
                ? weightedSum.divide(BigDecimal.valueOf(weightedCredits), 2, RoundingMode.HALF_UP)
                : CERO;
        String condition = resolveCondition(student, !details.isEmpty());

        boolean changed = !Integer.valueOf(approvedCredits).equals(student.getApprovedCredits())
                || student.getWeightedAverage() == null
                || student.getWeightedAverage().compareTo(weightedAverage) != 0
                || !condition.equals(student.getCondition());

        if (changed) {
            student.setApprovedCredits(approvedCredits);
            student.setWeightedAverage(weightedAverage);
            student.setCondition(condition);
            studentRepository.save(student);
        }
    }

    @Override
    @Transactional
    public void recalcularPorSeccion(Long sectionId) {
        if (sectionId == null) {
            return;
        }
        for (Long studentId : actaDetailRepository.findStudentIdsBySectionId(sectionId)) {
            recalcularEstudiante(studentId);
        }
    }

    private String resolveCondition(Estudiante student, boolean hasClosedDetails) {
        String current = student.getCondition();

        if (hasClosedDetails && hasCompletedPlan(student)) {
            return CONDICION_EGRESADO;
        }
        if (CONDICION_EGRESADO.equalsIgnoreCase(current)) {
            return CONDICION_REGULAR;
        }
        if (current == null || current.isBlank()) {
            return CONDICION_REGULAR;
        }
        return current;
    }

    /**
     * Un estudiante solo es egresado cuando tiene todos los cursos activos de
     * su plan de estudios aprobados en actas cerradas. Una suma de créditos no
     * es suficiente: planes incompletos o con datos faltantes nunca promueven.
     */
    private boolean hasCompletedPlan(Estudiante student) {
        if (student.getCareer() == null || student.getCareer().getId() == null
                || student.getId() == null) {
            return false;
        }
        PlanEstudio plan = planRepository
                .findFirstByCareerIdAndActiveTrueOrderByIdDesc(student.getCareer().getId())
                .orElse(null);
        if (plan == null || plan.getId() == null) {
            return false;
        }
        long totalCourses = planCourseRepository.countByPlanIdAndActiveTrue(plan.getId());
        if (totalCourses <= 0) {
            return false;
        }
        long approvedCourses = planCourseRepository
                .countApprovedCoursesByStudentAndPlan(student.getId(), plan.getId());
        return approvedCourses >= totalCourses;
    }
}
