package com.gestoracad.repository;

import com.gestoracad.entity.EvaluacionDocente;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repositorio de evaluaciones docentes.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Repository
public interface RepositorioEvaluacionDocente extends JpaRepository<EvaluacionDocente, Long> {

    Optional<EvaluacionDocente> findByStudentIdAndSectionIdAndActiveTrue(Long studentId, Long sectionId);

    List<EvaluacionDocente> findByStudentIdAndActiveTrueOrderByEvaluatedAtDesc(Long studentId);

    List<EvaluacionDocente> findBySectionIdAndActiveTrueOrderByEvaluatedAtDesc(Long sectionId);

    long countBySectionIdAndActiveTrue(Long sectionId);
}
