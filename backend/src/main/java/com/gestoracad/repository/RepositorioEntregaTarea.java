package com.gestoracad.repository;

import com.gestoracad.entity.EntregaTarea;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Repositorio de entregas de tareas.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Repository
public interface RepositorioEntregaTarea extends JpaRepository<EntregaTarea, Long> {

    Optional<EntregaTarea> findByTaskIdAndStudentIdAndActiveTrue(Long taskId, Long studentId);

    List<EntregaTarea> findByStudentIdAndTaskIdInAndActiveTrue(Long studentId, Collection<Long> taskIds);

    List<EntregaTarea> findByTaskIdAndActiveTrueOrderBySubmittedAtAsc(Long taskId);

    long countByTaskIdAndActiveTrue(Long taskId);

    @Query("SELECT COUNT(e) FROM EntregaTarea e "
            + "WHERE e.task.section.id = :sectionId AND e.active = true AND e.score IS NULL")
    long countPendingBySectionId(@Param("sectionId") Long sectionId);
}
