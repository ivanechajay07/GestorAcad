package com.gestoracad.repository;

import com.gestoracad.entity.RubricaCriterio;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repositorio de criterios de rúbrica.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Repository
public interface RepositorioRubricaCriterio extends JpaRepository<RubricaCriterio, Long> {

    List<RubricaCriterio> findByEvaluationIdAndActiveTrueOrderByOrderAscIdAsc(Long evaluationId);
}
