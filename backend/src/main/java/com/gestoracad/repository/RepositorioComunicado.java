package com.gestoracad.repository;

import com.gestoracad.entity.Comunicado;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * Repositorio de comunicados por sección.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Repository
public interface RepositorioComunicado extends JpaRepository<Comunicado, Long> {

    List<Comunicado> findBySectionIdAndActiveTrueOrderByPublishedAtDesc(Long sectionId);

    List<Comunicado> findBySectionIdInAndActiveTrueOrderByPublishedAtDesc(Collection<Long> sectionIds);
}
