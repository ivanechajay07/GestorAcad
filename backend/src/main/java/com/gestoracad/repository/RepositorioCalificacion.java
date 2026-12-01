package com.gestoracad.repository;

import com.gestoracad.entity.Calificacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repositorio de calificaciones.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Repository
public interface RepositorioCalificacion extends JpaRepository<Calificacion, Long> {

    List<Calificacion> findByEvaluationIdAndActiveTrue(Long evaluationId);

    Optional<Calificacion> findByEvaluationIdAndStudentId(Long evaluationId, Long studentId);

    Optional<Calificacion> findByEvaluationIdAndStudentIdAndActiveTrueAndDeletedAtIsNull(
            Long evaluationId, Long studentId);

    @Query("SELECT c FROM Calificacion c JOIN FETCH c.evaluation e JOIN FETCH c.student s "
            + "WHERE e.section.id = :sectionId AND c.active = true AND c.deletedAt IS NULL")
    List<Calificacion> findActiveBySectionId(@Param("sectionId") Long sectionId);

    @Query("SELECT c FROM Calificacion c JOIN FETCH c.evaluation e JOIN FETCH c.student s "
            + "WHERE e.section.id = :sectionId")
    List<Calificacion> findAllBySectionId(@Param("sectionId") Long sectionId);

    @Query("SELECT COUNT(c) FROM Calificacion c JOIN c.evaluation e WHERE c.student.id = :studentId "
            + "AND c.active = true AND c.deletedAt IS NULL "
            + "AND e.active = true AND e.published = true AND c.updatedAt >= :since")
    long countRecentByStudentId(@Param("studentId") Long studentId,
                                @Param("since") LocalDateTime since);

    @Query("SELECT MAX(c.updatedAt) FROM Calificacion c JOIN c.evaluation e WHERE c.student.id = :studentId "
            + "AND c.active = true AND c.deletedAt IS NULL "
            + "AND e.active = true AND e.published = true AND c.updatedAt >= :since")
    LocalDateTime findLatestUpdateByStudentId(@Param("studentId") Long studentId,
                                              @Param("since") LocalDateTime since);
}
