package com.gestoracad.repository;

import com.gestoracad.entity.TareaCurso;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * Repositorio de tareas de curso.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Repository
public interface RepositorioTareaCurso extends JpaRepository<TareaCurso, Long> {

    List<TareaCurso> findBySectionIdAndActiveTrueOrderByDueDateAsc(Long sectionId);

    List<TareaCurso> findBySectionIdInAndActiveTrueOrderByDueDateAsc(Collection<Long> sectionIds);
}
