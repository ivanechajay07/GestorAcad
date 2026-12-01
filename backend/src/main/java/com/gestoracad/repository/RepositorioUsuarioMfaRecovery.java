package com.gestoracad.repository;

import com.gestoracad.entity.UsuarioMfaRecovery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repositorio JPA de los códigos de recuperación MFA.
 * Solo almacena hashes SHA-256 y permite consumir cada código una única vez.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Repository
public interface RepositorioUsuarioMfaRecovery extends JpaRepository<UsuarioMfaRecovery, Long> {

    List<UsuarioMfaRecovery> findByUsuarioId(Long usuarioId);

    Optional<UsuarioMfaRecovery> findByUsuarioIdAndCodeHashAndUsedAtIsNull(Long usuarioId, String codeHash);

    /**
     * Elimina todos los códigos de recuperación de una cuenta. Se usa al
     * regenerar el setup o al desactivar MFA.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Transactional
    @Query("DELETE FROM UsuarioMfaRecovery r WHERE r.usuarioId = :usuarioId")
    int eliminarPorUsuario(@Param("usuarioId") Long usuarioId);

    /**
     * Consume un código de forma atómica: solo lo marca como usado si sigue
     * disponible. Devuelve 1 cuando se consumió y 0 cuando otra solicitud ya lo
     * utilizó.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE UsuarioMfaRecovery r SET r.usedAt = :ahora "
            + "WHERE r.id = :id AND r.usedAt IS NULL")
    int marcarUsadoSiNoUsado(@Param("id") Long id, @Param("ahora") LocalDateTime ahora);

    /**
     * Elimina los códigos de recuperación MFA ya utilizados cuya fecha de uso
     * es anterior al corte de retención indicado.
     *
     * @param corte límite temporal (normalmente ahora menos los días de retención)
     * @return cantidad de registros eliminados
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM UsuarioMfaRecovery r "
            + "WHERE r.usedAt IS NOT NULL AND r.usedAt < :corte")
    int eliminarUsadosAnterioresA(@Param("corte") LocalDateTime corte);
}
