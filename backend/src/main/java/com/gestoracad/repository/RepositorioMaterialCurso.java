package com.gestoracad.repository;

import com.gestoracad.entity.MaterialCurso;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * Repositorio de materiales de curso.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Repository
public interface RepositorioMaterialCurso extends JpaRepository<MaterialCurso, Long> {

    List<MaterialCurso> findBySectionIdAndActiveTrueOrderByPublishedAtDesc(Long sectionId);

    List<MaterialCurso> findBySectionIdInAndActiveTrueOrderByPublishedAtDesc(Collection<Long> sectionIds);
}
