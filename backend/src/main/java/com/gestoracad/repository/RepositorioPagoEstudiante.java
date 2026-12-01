package com.gestoracad.repository;

import com.gestoracad.entity.PagoEstudiante;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repositorio de pagos y obligaciones del estudiante.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Repository
public interface RepositorioPagoEstudiante extends JpaRepository<PagoEstudiante, Long> {

    List<PagoEstudiante> findByStudentIdAndActiveTrueOrderByDueDateAsc(Long studentId);
}
