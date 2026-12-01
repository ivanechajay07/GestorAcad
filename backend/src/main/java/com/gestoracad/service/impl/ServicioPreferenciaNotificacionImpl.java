package com.gestoracad.service.impl;

import com.gestoracad.dto.DtoPreferenciaNotificacion;
import com.gestoracad.entity.PreferenciaNotificacion;
import com.gestoracad.entity.Usuario;
import com.gestoracad.exception.ExcepcionRecursoNoEncontrado;
import com.gestoracad.repository.RepositorioPreferenciaNotificacion;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.security.UtilidadesSeguridad;
import com.gestoracad.service.ServicioPreferenciaNotificacion;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Implementación de las preferencias de notificación por usuario.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Service
public class ServicioPreferenciaNotificacionImpl implements ServicioPreferenciaNotificacion {

    private final RepositorioPreferenciaNotificacion preferenceRepository;
    private final RepositorioUsuario userRepository;

    public ServicioPreferenciaNotificacionImpl(
            RepositorioPreferenciaNotificacion preferenceRepository,
            RepositorioUsuario userRepository) {
        this.preferenceRepository = preferenceRepository;
        this.userRepository = userRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public DtoPreferenciaNotificacion obtener() {
        Long userId = currentUserId();
        return preferenceRepository.findByUserId(userId)
                .map(this::toDto)
                .orElseGet(() -> new DtoPreferenciaNotificacion(true, true));
    }

    @Override
    @Transactional
    public DtoPreferenciaNotificacion actualizar(boolean emailEnabled, boolean pushEnabled) {
        Long userId = currentUserId();
        PreferenciaNotificacion preference = preferenceRepository.findByUserId(userId)
                .orElseGet(() -> nuevaPreferencia(userId));
        preference.setEmailEnabled(emailEnabled);
        preference.setPushEnabled(pushEnabled);
        preferenceRepository.save(preference);
        return toDto(preference);
    }

    private PreferenciaNotificacion nuevaPreferencia(Long userId) {
        PreferenciaNotificacion preference = new PreferenciaNotificacion();
        Usuario user = userRepository.getReferenceById(userId);
        preference.setUser(user);
        preference.setEmailEnabled(true);
        preference.setPushEnabled(true);
        preference.setActive(true);
        return preference;
    }

    private DtoPreferenciaNotificacion toDto(PreferenciaNotificacion preference) {
        return new DtoPreferenciaNotificacion(
                preference.isEmailEnabled(), preference.isPushEnabled());
    }

    private Long currentUserId() {
        String username = UtilidadesSeguridad.getCurrentUsername();
        return userRepository.findByUsername(username)
                .map(Usuario::getId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Usuario", "username", username));
    }
}
