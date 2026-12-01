package com.gestoracad.repository;

import com.gestoracad.entity.ComunicadoLectura;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Repositorio de lecturas de comunicados.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Repository
public interface RepositorioComunicadoLectura extends JpaRepository<ComunicadoLectura, Long> {

    Optional<ComunicadoLectura> findByAnnouncementIdAndStudentIdAndActiveTrue(Long announcementId, Long studentId);

    List<ComunicadoLectura> findByStudentIdAndAnnouncementIdInAndActiveTrue(Long studentId,
                                                                          Collection<Long> announcementIds);

    long countByAnnouncementIdAndActiveTrue(Long announcementId);
}
