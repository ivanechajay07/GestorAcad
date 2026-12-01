package com.gestoracad.repository;

import com.gestoracad.entity.CalificacionCriterio;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repositorio de puntajes de rúbrica por calificación.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Repository
public interface RepositorioCalificacionCriterio extends JpaRepository<CalificacionCriterio, Long> {

    List<CalificacionCriterio> findByGradeIdAndActiveTrue(Long gradeId);

    Optional<CalificacionCriterio> findByGradeIdAndCriterionId(Long gradeId, Long criterionId);
}
