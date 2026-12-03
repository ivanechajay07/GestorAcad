package com.gestoracad.repository;

import com.gestoracad.entity.PlanCurso;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repositorio JPA de la malla curricular.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Repository
public interface RepositorioPlanCurso extends JpaRepository<PlanCurso, Long> {

    List<PlanCurso> findByPlanIdAndActiveTrueOrderByCycleAscCourseCodeAsc(Long planId);

    Optional<PlanCurso> findByIdAndPlanId(Long id, Long planId);

    Optional<PlanCurso> findByPlanIdAndCourseId(Long planId, Long courseId);

    boolean existsByPlanIdAndCourseIdAndActiveTrue(Long planId, Long courseId);

    long countByPlanIdAndActiveTrue(Long planId);

    @Query("SELECT COALESCE(SUM(pc.course.credits), 0) FROM PlanCurso pc "
            + "WHERE pc.plan.id = :planId AND pc.active = true")
    Integer sumCreditsByPlanId(@Param("planId") Long planId);

    @Query("SELECT pc FROM PlanCurso pc "
            + "JOIN FETCH pc.plan p JOIN FETCH p.career c JOIN FETCH c.faculty f "
            + "WHERE pc.course.id = :courseId AND pc.active = true "
            + "AND p.active = true AND c.active = true")
    List<PlanCurso> findActiveByCourseIdWithCareerAndFaculty(@Param("courseId") Long courseId);

    /**
     * Cantidad de cursos activos del plan aprobados por el estudiante en actas
     * cerradas. Cuenta cursos distintos para evitar duplicados por repeticiones.
     *
     * @param studentId identificador del estudiante
     * @param planId    identificador del plan de estudios
     * @return cantidad de cursos del plan con al menos un detalle aprobado
     */
    @Query("SELECT COUNT(DISTINCT pc.course.id) FROM PlanCurso pc "
            + "WHERE pc.plan.id = :planId AND pc.active = true AND EXISTS ("
            + "SELECT d.id FROM ActaDetalle d "
            + "WHERE d.student.id = :studentId AND d.acta.status = 'CERRADA' "
            + "AND d.acta.section.course.id = pc.course.id "
            + "AND d.approved = true AND d.active = true)")
    long countApprovedCoursesByStudentAndPlan(@Param("studentId") Long studentId,
                                              @Param("planId") Long planId);
}
