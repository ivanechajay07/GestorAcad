package com.gestoracad.service;

import com.gestoracad.dto.DtoMensajeDirecto;
import com.gestoracad.entity.Usuario;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.service.impl.ServicioEventosMensajeriaImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ServicioEventosMensajeriaTest {

    @Mock private RepositorioUsuario userRepository;
    @Mock private ObjectMapper objectMapper;
    @InjectMocks private ServicioEventosMensajeriaImpl service;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void subscribeCreaUnCanalParaElUsuarioAutenticado() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("carlos", null, List.of()));
        Usuario user = new Usuario();
        user.setId(2L);
        user.setUsername("carlos");
        when(userRepository.findByUsername("carlos")).thenReturn(Optional.of(user));

        SseEmitter emitter = service.subscribe();

        assertNotNull(emitter);
    }

    @Test
    void publicarSinConexionesActivasNoFalla() {
        DtoMensajeDirecto message = new DtoMensajeDirecto();
        message.setId(1L);
        message.setContent("Sin conexiones");

        service.publishToUser(99L, message);
    }

    @Test
    void publicarLecturaSinConexionesActivasNoFalla() {
        service.publishRead(99L, new com.gestoracad.dto.DtoLecturaMensaje());
    }
}
