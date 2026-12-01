package com.gestoracad.service;

import com.gestoracad.service.impl.ServicioCorreoImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ServicioCorreoImplTest {

    @Mock private ObjectProvider<JavaMailSender> mailSenderProvider;
    @Mock private JavaMailSender mailSender;

    @Test
    void noEnviaSiLaIntegracionEstaDeshabilitada() {
        ServicioCorreoImpl service = new ServicioCorreoImpl(
                mailSenderProvider, false, "no-reply@test", "http://localhost:3010");

        boolean sent = service.enviar("lucia@test", "Asunto", "Mensaje", "/ruta");

        assertFalse(sent);
        verifyNoInteractions(mailSenderProvider);
    }

    @Test
    void enviaCorreoConEnlaceAlPortalCuandoEstaHabilitado() {
        ServicioCorreoImpl service = new ServicioCorreoImpl(
                mailSenderProvider, true, "no-reply@test", "http://localhost:3010/");
        when(mailSenderProvider.getIfAvailable()).thenReturn(mailSender);

        boolean sent = service.enviar("lucia@test", "Nota publicada", "Ya puedes revisar tu nota.", "/my-progress");

        assertTrue(sent);
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage message = captor.getValue();
        assertTrue(message.getSubject().contains("Nota publicada"));
        assertTrue(message.getText().contains("http://localhost:3010/my-progress"));
        assertTrue(message.getText().contains("No respondas"));
    }

    @Test
    void noEnviaSinDestinatario() {
        ServicioCorreoImpl service = new ServicioCorreoImpl(
                mailSenderProvider, true, "no-reply@test", "http://localhost:3010");

        assertFalse(service.enviar("", "Asunto", "Mensaje", null));
    }
}
