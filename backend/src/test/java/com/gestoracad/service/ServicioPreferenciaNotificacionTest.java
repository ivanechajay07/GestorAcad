package com.gestoracad.service;

import com.gestoracad.dto.DtoPreferenciaNotificacion;
import com.gestoracad.entity.PreferenciaNotificacion;
import com.gestoracad.entity.Usuario;
import com.gestoracad.repository.RepositorioPreferenciaNotificacion;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.service.impl.ServicioPreferenciaNotificacionImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ServicioPreferenciaNotificacionTest {

    @Mock private RepositorioPreferenciaNotificacion preferenceRepository;
    @Mock private RepositorioUsuario userRepository;
    @InjectMocks private ServicioPreferenciaNotificacionImpl service;

    private Usuario user;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("lucia", "n/a", List.of()));
        user = new Usuario();
        user.setId(3L);
        user.setUsername("lucia");
        user.setEmail("lucia@test");
        when(userRepository.findByUsername("lucia")).thenReturn(Optional.of(user));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void devuelveValoresPorDefectoCuandoNoHayPreferencias() {
        when(preferenceRepository.findByUserId(3L)).thenReturn(Optional.empty());

        DtoPreferenciaNotificacion dto = service.obtener();

        assertTrue(dto.isEmailEnabled());
        assertTrue(dto.isPushEnabled());
        verify(preferenceRepository, never()).save(any(PreferenciaNotificacion.class));
    }

    @Test
    void devuelveLaPreferenciaExistente() {
        when(preferenceRepository.findByUserId(3L)).thenReturn(Optional.of(preference(false, true)));

        DtoPreferenciaNotificacion dto = service.obtener();

        assertFalse(dto.isEmailEnabled());
        assertTrue(dto.isPushEnabled());
    }

    @Test
    void actualizaLaPreferenciaExistente() {
        PreferenciaNotificacion existente = preference(true, true);
        when(preferenceRepository.findByUserId(3L)).thenReturn(Optional.of(existente));

        DtoPreferenciaNotificacion dto = service.actualizar(false, false);

        assertFalse(dto.isEmailEnabled());
        assertFalse(dto.isPushEnabled());
        assertFalse(existente.isEmailEnabled());
        assertFalse(existente.isPushEnabled());
        verify(preferenceRepository).save(existente);
    }

    @Test
    void creaLaPreferenciaCuandoNoExiste() {
        when(preferenceRepository.findByUserId(3L)).thenReturn(Optional.empty());
        when(userRepository.getReferenceById(3L)).thenReturn(user);

        DtoPreferenciaNotificacion dto = service.actualizar(false, true);

        ArgumentCaptor<PreferenciaNotificacion> captor =
                ArgumentCaptor.forClass(PreferenciaNotificacion.class);
        verify(preferenceRepository).save(captor.capture());
        PreferenciaNotificacion guardada = captor.getValue();
        assertSame(user, guardada.getUser());
        assertFalse(guardada.isEmailEnabled());
        assertTrue(guardada.isPushEnabled());
        assertFalse(dto.isEmailEnabled());
        assertTrue(dto.isPushEnabled());
    }

    private static PreferenciaNotificacion preference(boolean emailEnabled, boolean pushEnabled) {
        PreferenciaNotificacion preference = new PreferenciaNotificacion();
        preference.setEmailEnabled(emailEnabled);
        preference.setPushEnabled(pushEnabled);
        return preference;
    }
}
