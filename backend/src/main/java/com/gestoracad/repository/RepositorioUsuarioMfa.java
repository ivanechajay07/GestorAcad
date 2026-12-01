package com.gestoracad.repository;

import com.gestoracad.entity.UsuarioMfa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Repositorio JPA de la configuración MFA por cuenta.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Repository
public interface RepositorioUsuarioMfa extends JpaRepository<UsuarioMfa, Long> {
}
