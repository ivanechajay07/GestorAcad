package com.gestoracad.service;

import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.Notificacion;
import com.gestoracad.entity.PreferenciaNotificacion;
import com.gestoracad.entity.Usuario;
import com.gestoracad.mapper.MapeadorNotificacion;
import com.gestoracad.repository.RepositorioMatricula;
import com.gestoracad.repository.RepositorioNotificacion;
import com.gestoracad.repository.RepositorioPreferenciaNotificacion;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.service.impl.ServicioNotificacionImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ServicioNotificacionPersistenteTest {

    @Mock private RepositorioNotificacion notificationRepository;
    @Mock private RepositorioUsuario userRepository;
    @Mock private RepositorioMatricula enrollmentRepository;
    @Mock private RepositorioPreferenciaNotificacion preferenceRepository;
    @Mock private MapeadorNotificacion notificationMapper;
    @Mock private ServicioCorreoOutbox correoOutboxService;
    @InjectMocks private ServicioNotificacionImpl service;

    @Test
    void guardaLaNotificacionYEncolaCorreoCuandoEstaHabilitado() {
        Usuario user = user("lucia@test");
        when(userRepository.getReferenceById(3L)).thenReturn(user);
        when(preferenceRepository.findByUserId(3L)).thenReturn(Optional.of(preference(true)));

        service.notificarEstudiante(student(3L), "NOTA", "Nota publicada", "Revisa tu nota.", "/my-progress");

        verify(notificationRepository).save(any(Notificacion.class));
        verify(correoOutboxService).encolar(
                eq("lucia@test"), eq("Nota publicada"), eq("Revisa tu nota."), eq("/my-progress"));
    }

    @Test
    void encolaCorreoConPreferenciaPorDefectoCuandoNoExisteFila() {
        Usuario user = user("lucia@test");
        when(userRepository.getReferenceById(3L)).thenReturn(user);
        when(preferenceRepository.findByUserId(3L)).thenReturn(Optional.empty());

        service.notificarEstudiante(student(3L), "NOTA", "Nota publicada", "Revisa tu nota.", "/my-progress");

        verify(notificationRepository).save(any(Notificacion.class));
        verify(correoOutboxService).encolar(
                eq("lucia@test"), eq("Nota publicada"), eq("Revisa tu nota."), eq("/my-progress"));
    }

    @Test
    void noEncolaCorreoSiElUsuarioDesactivoElEmail() {
        Usuario user = user("lucia@test");
        when(userRepository.getReferenceById(3L)).thenReturn(user);
        when(preferenceRepository.findByUserId(3L)).thenReturn(Optional.of(preference(false)));

        service.notificarEstudiante(student(3L), "NOTA", "Nota publicada", "Revisa tu nota.", "/my-progress");

        verify(notificationRepository).save(any(Notificacion.class));
        verifyNoInteractions(correoOutboxService);
    }

    @Test
    void noEncolaCorreoSiElUsuarioNoTieneEmail() {
        when(userRepository.getReferenceById(3L)).thenReturn(user("  "));

        service.notificarEstudiante(student(3L), "NOTA", "Nota publicada", "Revisa tu nota.", "/my-progress");

        verify(notificationRepository).save(any(Notificacion.class));
        verify(preferenceRepository, never()).findByUserId(anyLong());
        verify(correoOutboxService, never())
                .encolar(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void laNotificacionPersisteAunqueElOutboxFalle() {
        Usuario user = user("lucia@test");
        when(userRepository.getReferenceById(3L)).thenReturn(user);
        when(preferenceRepository.findByUserId(3L)).thenReturn(Optional.empty());
        when(correoOutboxService.encolar(anyString(), anyString(), anyString(), anyString()))
                .thenThrow(new IllegalStateException("SMTP caído"));

        service.notificarEstudiante(student(3L), "NOTA", "Nota publicada", "Revisa tu nota.", "/my-progress");

        verify(notificationRepository).save(any(Notificacion.class));
    }

    private static Usuario user(String email) {
        Usuario user = new Usuario();
        user.setId(3L);
        user.setUsername("lucia");
        user.setEmail(email);
        return user;
    }

    private static PreferenciaNotificacion preference(boolean emailEnabled) {
        PreferenciaNotificacion preference = new PreferenciaNotificacion();
        preference.setEmailEnabled(emailEnabled);
        preference.setPushEnabled(true);
        return preference;
    }

    private static Estudiante student(Long userId) {
        Estudiante student = new Estudiante();
        student.setId(1L);
        student.setUserId(userId);
        student.setCode("2023-010482");
        student.setFirstName("Lucía");
        student.setLastName("Vega");
        return student;
    }
}
