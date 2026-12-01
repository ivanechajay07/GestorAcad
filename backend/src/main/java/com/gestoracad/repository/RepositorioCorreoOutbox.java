package com.gestoracad.repository;

import com.gestoracad.entity.CorreoOutbox;
import com.gestoracad.entity.EstadoCorreoOutbox;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * Repositorio de la cola de correos salientes.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Repository
public interface RepositorioCorreoOutbox extends JpaRepository<CorreoOutbox, Long> {

    /**
     * Recupera un lote acotado de correos reintentables ordenados por antigüedad.
     * Los correos con {@code intentos >= maxIntentos} quedan fuera del lote.
     */
    List<CorreoOutbox> findTop50ByEstadoInAndIntentosLessThanAndProgramadoAtLessThanEqualAndActiveTrueOrderByProgramadoAtAsc(
            Collection<EstadoCorreoOutbox> estados, int maxIntentos, LocalDateTime ahora);
}
