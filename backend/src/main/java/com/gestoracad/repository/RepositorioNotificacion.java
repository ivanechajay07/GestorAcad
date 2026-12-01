package com.gestoracad.repository;

import com.gestoracad.entity.Notificacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repositorio de notificaciones persistentes.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Repository
public interface RepositorioNotificacion extends JpaRepository<Notificacion, Long> {

    List<Notificacion> findByUserIdAndActiveTrueOrderByCreatedAtDesc(Long userId);

    Optional<Notificacion> findByIdAndUserIdAndActiveTrue(Long id, Long userId);

    long countByUserIdAndReadFalseAndActiveTrue(Long userId);

    @Modifying
    @Query("UPDATE Notificacion n SET n.read = true, n.readAt = :readAt "
            + "WHERE n.user.id = :userId AND n.read = false AND n.active = true")
    int markAllRead(@Param("userId") Long userId, @Param("readAt") LocalDateTime readAt);
}
