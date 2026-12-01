package com.gestoracad.repository;

import com.gestoracad.entity.RecuperacionContrasena;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Repositorio JPA de los tokens de recuperación de contraseña.
 * Solo se consulta y persiste el hash SHA-256 del token.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Repository
public interface RepositorioRecuperacionContrasena extends JpaRepository<RecuperacionContrasena, Long> {

    /** Busca un token por su hash incluyendo la cuenta asociada. */
    @Query("SELECT r FROM RecuperacionContrasena r JOIN FETCH r.usuario WHERE r.tokenHash = :tokenHash")
    Optional<RecuperacionContrasena> findByTokenHashConUsuario(@Param("tokenHash") String tokenHash);

    /**
     * Invalida (marca como usados) todos los tokens pendientes de una cuenta.
     * Se ejecuta antes de emitir un token nuevo para que solo el último sea válido.
     */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE RecuperacionContrasena r SET r.usadoAt = :ahora "
            + "WHERE r.usuario.id = :usuarioId AND r.usadoAt IS NULL")
    int invalidarPendientes(@Param("usuarioId") Long usuarioId, @Param("ahora") LocalDateTime ahora);

    /**
     * Consume un token de forma atómica: solo lo marca como usado si sigue
     * vigente y no fue utilizado. Devuelve 1 cuando se consumió y 0 cuando ya
     * fue reutilizado o expiró (incluida una carrera entre dos solicitudes).
     */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE RecuperacionContrasena r SET r.usadoAt = :ahora "
            + "WHERE r.tokenHash = :tokenHash AND r.usadoAt IS NULL AND r.expiraAt > :ahora")
    int marcarUsadoSiVigente(@Param("tokenHash") String tokenHash, @Param("ahora") LocalDateTime ahora);

    /**
     * Elimina los tokens ya consumidos o expirados cuya fecha de uso o de
     * expiración es anterior al corte de retención indicado.
     *
     * @param corte límite temporal (normalmente ahora menos los días de retención)
     * @return cantidad de registros eliminados
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM RecuperacionContrasena r "
            + "WHERE (r.usadoAt IS NOT NULL AND r.usadoAt < :corte) "
            + "OR r.expiraAt < :corte")
    int eliminarUsadosOExpiradosAnterioresA(@Param("corte") LocalDateTime corte);
}
