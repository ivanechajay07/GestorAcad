package com.gestoracad.scheduler;

import com.gestoracad.repository.RepositorioRecuperacionContrasena;
import com.gestoracad.repository.RepositorioUsuarioMfaRecovery;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Limpieza periódica de tokens de seguridad obsoletos.
 * Elimina los tokens de recuperación de contraseña usados o expirados y los
 * códigos de recuperación MFA consumidos cuando superan la ventana de retención.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Component
public class LimpiezaTokensSeguridad {

    private static final Logger log = LoggerFactory.getLogger(LimpiezaTokensSeguridad.class);

    private final RepositorioRecuperacionContrasena passwordResetRepository;
    private final RepositorioUsuarioMfaRecovery mfaRecoveryRepository;

    @Value("${application.security.cleanup.retention-days:7}")
    private long retentionDays = 7;

    public LimpiezaTokensSeguridad(RepositorioRecuperacionContrasena passwordResetRepository,
                                   RepositorioUsuarioMfaRecovery mfaRecoveryRepository) {
        this.passwordResetRepository = passwordResetRepository;
        this.mfaRecoveryRepository = mfaRecoveryRepository;
    }

    /**
     * Ejecuta la limpieza diaria. El corte se calcula hacia atrás desde el
     * instante actual según {@code application.security.cleanup.retention-days}.
     */
    @Scheduled(cron = "${application.security.cleanup.cron:0 0 3 * * *}")
    @Transactional
    public void limpiar() {
        LocalDateTime corte = LocalDateTime.now().minusDays(Math.max(1L, retentionDays));

        int tokensRecuperacion = passwordResetRepository
                .eliminarUsadosOExpiradosAnterioresA(corte);
        int codigosMfa = mfaRecoveryRepository.eliminarUsadosAnterioresA(corte);

        log.info("Limpieza de tokens de seguridad completada: {} recuperación, {} MFA "
                        + "(retención {} días)",
                tokensRecuperacion, codigosMfa, Math.max(1L, retentionDays));
    }
}
