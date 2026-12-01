package com.gestoracad.service;

import com.gestoracad.entity.CorreoOutbox;
import com.gestoracad.entity.EstadoCorreoOutbox;
import com.gestoracad.repository.RepositorioCorreoOutbox;
import com.gestoracad.service.impl.ServicioCorreoOutboxImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ServicioCorreoOutboxTest {

    @Mock private RepositorioCorreoOutbox outboxRepository;
    @Mock private ServicioCorreo emailService;
    @InjectMocks private ServicioCorreoOutboxImpl service;

    @Test
    void encolarCreaUnCorreoPendiente() {
        boolean encolado = service.encolar(
                "lucia@test", "Nota publicada", "Revisa tu nota.", "/my-progress");

        ArgumentCaptor<CorreoOutbox> captor = ArgumentCaptor.forClass(CorreoOutbox.class);
        verify(outboxRepository).save(captor.capture());
        CorreoOutbox correo = captor.getValue();
        assertTrue(encolado);
        assertEquals("lucia@test", correo.getDestinatario());
        assertEquals("Nota publicada", correo.getAsunto());
        assertEquals("Revisa tu nota.", correo.getCuerpo());
        assertEquals("/my-progress", correo.getEnlace());
        assertEquals(EstadoCorreoOutbox.PENDIENTE, correo.getEstado());
        assertEquals(0, correo.getIntentos());
        assertNotNull(correo.getProgramadoAt());
    }

    @Test
    void procesaPendienteYLoMarcaComoEnviado() {
        CorreoOutbox correo = correoPendiente(0);
        when(emailService.estaHabilitado()).thenReturn(true);
        when(outboxRepository
                .findTop50ByEstadoInAndIntentosLessThanAndProgramadoAtLessThanEqualAndActiveTrueOrderByProgramadoAtAsc(
                        anyCollection(), eq(5), any(LocalDateTime.class)))
                .thenReturn(List.of(correo));
        when(emailService.enviar("lucia@test", "Nota publicada", "Revisa tu nota.", "/my-progress"))
                .thenReturn(true);

        int enviados = service.procesarPendientes();

        assertEquals(1, enviados);
        assertEquals(EstadoCorreoOutbox.ENVIADO, correo.getEstado());
        assertNotNull(correo.getEnviadoAt());
        assertNull(correo.getUltimoError());
        verify(outboxRepository).save(correo);
    }

    @Test
    void falloIncrementaIntentosYMarcaFallido() {
        CorreoOutbox correo = correoPendiente(0);
        when(emailService.estaHabilitado()).thenReturn(true);
        when(outboxRepository
                .findTop50ByEstadoInAndIntentosLessThanAndProgramadoAtLessThanEqualAndActiveTrueOrderByProgramadoAtAsc(
                        anyCollection(), eq(5), any(LocalDateTime.class)))
                .thenReturn(List.of(correo));
        when(emailService.enviar(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(false);

        int enviados = service.procesarPendientes();

        assertEquals(0, enviados);
        assertEquals(1, correo.getIntentos());
        assertEquals(EstadoCorreoOutbox.FALLIDO, correo.getEstado());
        assertNotNull(correo.getUltimoError());
        assertTrue(correo.getUltimoError().contains("intento 1 de 5"));
        verify(outboxRepository).save(correo);
    }

    @Test
    void falloEnElUltimoIntentoIndicaMaximoAlcanzado() {
        CorreoOutbox correo = correoPendiente(4);
        when(emailService.estaHabilitado()).thenReturn(true);
        when(outboxRepository
                .findTop50ByEstadoInAndIntentosLessThanAndProgramadoAtLessThanEqualAndActiveTrueOrderByProgramadoAtAsc(
                        anyCollection(), eq(5), any(LocalDateTime.class)))
                .thenReturn(List.of(correo));
        when(emailService.enviar(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(false);

        service.procesarPendientes();

        assertEquals(5, correo.getIntentos());
        assertEquals(EstadoCorreoOutbox.FALLIDO, correo.getEstado());
        assertTrue(correo.getUltimoError().contains("máximo de intentos alcanzado"));
    }

    @Test
    void noProcesaNiConsumeIntentosSiElCorreoEstaDeshabilitado() {
        when(emailService.estaHabilitado()).thenReturn(false);

        int enviados = service.procesarPendientes();

        assertEquals(0, enviados);
        verifyNoInteractions(outboxRepository);
    }

    private static CorreoOutbox correoPendiente(int intentos) {
        CorreoOutbox correo = new CorreoOutbox();
        correo.setId(1L);
        correo.setDestinatario("lucia@test");
        correo.setAsunto("Nota publicada");
        correo.setCuerpo("Revisa tu nota.");
        correo.setEnlace("/my-progress");
        correo.setEstado(EstadoCorreoOutbox.PENDIENTE);
        correo.setIntentos(intentos);
        correo.setProgramadoAt(LocalDateTime.now().minusSeconds(5));
        correo.setActive(true);
        return correo;
    }
}
