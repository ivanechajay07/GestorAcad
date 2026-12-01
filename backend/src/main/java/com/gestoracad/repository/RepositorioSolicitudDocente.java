package com.gestoracad.repository;

import com.gestoracad.entity.SolicitudDocente;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RepositorioSolicitudDocente extends JpaRepository<SolicitudDocente, Long> {

    List<SolicitudDocente> findByStatusAndActiveTrueOrderByCreatedAtAsc(String status);

    List<SolicitudDocente> findByActiveTrueOrderByCreatedAtDesc();

    List<SolicitudDocente> findBySectionIdAndActiveTrueOrderByCreatedAtDesc(Long sectionId);

    List<SolicitudDocente> findByStudentIdAndTypeAndActiveTrueOrderByCreatedAtDesc(Long studentId, String type);

    List<SolicitudDocente> findBySectionIdAndTypeAndActiveTrueOrderByCreatedAtDesc(Long sectionId, String type);

    boolean existsByTypeAndEvaluationIdAndStudentIdAndStatusAndActiveTrue(
            String type, Long evaluationId, Long studentId, String status);

    boolean existsByTypeAndSectionIdAndStatusAndActiveTrue(String type, Long sectionId, String status);
}
