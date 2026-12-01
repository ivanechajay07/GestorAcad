package com.gestoracad.repository;

import com.gestoracad.entity.SolicitudAcademica;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repositorio de solicitudes académicas.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Repository
public interface RepositorioSolicitudAcademica extends JpaRepository<SolicitudAcademica, Long> {

    List<SolicitudAcademica> findByStudentIdAndActiveTrueOrderByCreatedAtDesc(Long studentId);

    List<SolicitudAcademica> findAllByActiveTrueOrderByCreatedAtDesc();

    List<SolicitudAcademica> findByStatusAndActiveTrueOrderByCreatedAtDesc(String status);

    long countByStatusAndActiveTrue(String status);
}
