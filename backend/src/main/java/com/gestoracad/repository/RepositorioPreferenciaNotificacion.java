package com.gestoracad.repository;

import com.gestoracad.entity.PreferenciaNotificacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repositorio de preferencias de notificación por usuario.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Repository
public interface RepositorioPreferenciaNotificacion
        extends JpaRepository<PreferenciaNotificacion, Long> {

    Optional<PreferenciaNotificacion> findByUserId(Long userId);

    boolean existsByUserId(Long userId);
}
