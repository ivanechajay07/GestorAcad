package com.gestoracad.scheduler;

import com.gestoracad.repository.RepositorioRecuperacionContrasena;
import com.gestoracad.repository.RepositorioUsuarioMfaRecovery;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas de la limpieza programada de tokens de seguridad.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@ExtendWith(MockitoExtension.class)
class LimpiezaTokensSeguridadTest {

    @Mock
    private RepositorioRecuperacionContrasena passwordResetRepository;

    @Mock
    private RepositorioUsuarioMfaRecovery mfaRecoveryRepository;

    @InjectMocks
    private LimpiezaTokensSeguridad limpieza;

    @Test
    @DisplayName("La limpieza usa la retención por defecto de 7 días en ambos repositorios")
    void limpiezaUsaRetencionPorDefecto() {
        when(passwordResetRepository.eliminarUsadosOExpiradosAnterioresA(any()))
                .thenReturn(4);
        when(mfaRecoveryRepository.eliminarUsadosAnterioresA(any()))
                .thenReturn(2);

        LocalDateTime antes = LocalDateTime.now().minusDays(7).minusSeconds(2);
        limpieza.limpiar();
        LocalDateTime despues = LocalDateTime.now().minusDays(7).plusSeconds(2);

        ArgumentCaptor<LocalDateTime> corteRecuperacion =
                ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> corteMfa = ArgumentCaptor.forClass(LocalDateTime.class);

        verify(passwordResetRepository).eliminarUsadosOExpiradosAnterioresA(
                corteRecuperacion.capture());
        verify(mfaRecoveryRepository).eliminarUsadosAnterioresA(corteMfa.capture());

        assertVentana(corteRecuperacion.getValue(), antes, despues);
        assertVentana(corteMfa.getValue(), antes, despues);
    }

    @Test
    @DisplayName("La retención configurada desplaza el corte de limpieza")
    void limpiezaRespetaRetencionConfigurada() {
        ReflectionTestUtils.setField(limpieza, "retentionDays", 3L);
        when(passwordResetRepository.eliminarUsadosOExpiradosAnterioresA(any()))
                .thenReturn(0);
        when(mfaRecoveryRepository.eliminarUsadosAnterioresA(any()))
                .thenReturn(0);

        LocalDateTime antes = LocalDateTime.now().minusDays(3).minusSeconds(2);
        limpieza.limpiar();
        LocalDateTime despues = LocalDateTime.now().minusDays(3).plusSeconds(2);

        ArgumentCaptor<LocalDateTime> corte = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(passwordResetRepository).eliminarUsadosOExpiradosAnterioresA(corte.capture());

        assertVentana(corte.getValue(), antes, despues);
    }

    private void assertVentana(LocalDateTime corte, LocalDateTime minimo, LocalDateTime maximo) {
        assertFalse(corte.isBefore(minimo), "El corte no debe ser anterior a la ventana esperada");
        assertTrue(corte.isBefore(maximo), "El corte debe situarse dentro de la ventana esperada");
    }
}
