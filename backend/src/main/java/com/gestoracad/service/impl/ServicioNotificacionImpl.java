package com.gestoracad.service.impl;

import com.gestoracad.dto.DtoNotificacionPersistente;
import com.gestoracad.entity.Docente;
import com.gestoracad.entity.Estudiante;
import com.gestoracad.entity.Matricula;
import com.gestoracad.entity.Notificacion;
import com.gestoracad.entity.PreferenciaNotificacion;
import com.gestoracad.entity.Usuario;
import com.gestoracad.exception.ExcepcionRecursoNoEncontrado;
import com.gestoracad.mapper.MapeadorNotificacion;
import com.gestoracad.repository.RepositorioMatricula;
import com.gestoracad.repository.RepositorioNotificacion;
import com.gestoracad.repository.RepositorioPreferenciaNotificacion;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.security.UtilidadesSeguridad;
import com.gestoracad.service.ServicioNotificacion;
import com.gestoracad.service.ServicioCorreoOutbox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Implementación de notificaciones persistentes.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Service
public class ServicioNotificacionImpl implements ServicioNotificacion {

    private static final Logger log = LoggerFactory.getLogger(ServicioNotificacionImpl.class);

    private final RepositorioNotificacion notificationRepository;
    private final RepositorioUsuario userRepository;
    private final RepositorioMatricula enrollmentRepository;
    private final RepositorioPreferenciaNotificacion preferenceRepository;
    private final MapeadorNotificacion notificationMapper;
    private final ServicioCorreoOutbox correoOutboxService;

    public ServicioNotificacionImpl(RepositorioNotificacion notificationRepository,
                                    RepositorioUsuario userRepository,
                                    RepositorioMatricula enrollmentRepository,
                                    RepositorioPreferenciaNotificacion preferenceRepository,
                                    MapeadorNotificacion notificationMapper,
                                    ServicioCorreoOutbox correoOutboxService) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.preferenceRepository = preferenceRepository;
        this.notificationMapper = notificationMapper;
        this.correoOutboxService = correoOutboxService;
    }

    @Override
    @Transactional
    public void notificarEstudiante(Estudiante student, String type, String title, String message, String link) {
        if (student == null || student.getUserId() == null) {
            return;
        }
        create(userRepository.getReferenceById(student.getUserId()), type, title, message, link);
    }

    @Override
    @Transactional
    public void notificarDocente(Docente teacher, String type, String title, String message, String link) {
        if (teacher == null || teacher.getUserId() == null) {
            return;
        }
        create(userRepository.getReferenceById(teacher.getUserId()), type, title, message, link);
    }

    @Override
    @Transactional
    public void notificarEstudiantesDeSeccion(Long sectionId, String type, String title,
                                              String message, String link) {
        Set<Long> userIds = new LinkedHashSet<>();
        for (Matricula enrollment : enrollmentRepository.findActiveBySectionId(sectionId)) {
            Long userId = enrollment.getStudent().getUserId();
            if (userId != null) {
                userIds.add(userId);
            }
        }
        for (Long userId : userIds) {
            create(userRepository.getReferenceById(userId), type, title, message, link);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<DtoNotificacionPersistente> getMyNotifications() {
        Long userId = currentUserId();
        return notificationRepository.findByUserIdAndActiveTrueOrderByCreatedAtDesc(userId)
                .stream()
                .map(notificationMapper::toDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public long getMyUnreadCount() {
        return notificationRepository.countByUserIdAndReadFalseAndActiveTrue(currentUserId());
    }

    @Override
    @Transactional
    public DtoNotificacionPersistente markRead(Long notificationId) {
        Long userId = currentUserId();
        Notificacion notification = notificationRepository
                .findByIdAndUserIdAndActiveTrue(notificationId, userId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado(
                        "Notificación", "id", notificationId));
        if (!notification.isRead()) {
            notification.setRead(true);
            notification.setReadAt(LocalDateTime.now());
            notification = notificationRepository.save(notification);
        }
        return notificationMapper.toDto(notification);
    }

    @Override
    @Transactional
    public void markAllRead() {
        notificationRepository.markAllRead(currentUserId(), LocalDateTime.now());
    }

    private void create(Usuario user, String type, String title, String message, String link) {
        Notificacion notification = new Notificacion();
        notification.setUser(user);
        notification.setType(type);
        notification.setTitle(truncate(title, 200));
        notification.setMessage(truncate(message, 1000));
        notification.setLink(truncate(link, 255));
        notification.setRead(false);
        notification.setActive(true);
        notificationRepository.save(notification);
        encolarCorreo(user, title, message, link);
    }

    /**
     * Encola el correo respetando la preferencia del usuario. Cualquier error
     * del outbox se ignora: la notificación persistente ya quedó guardada.
     */
    private void encolarCorreo(Usuario user, String title, String message, String link) {
        if (user.getEmail() == null || user.getEmail().isBlank()) {
            return;
        }
        try {
            boolean emailHabilitado = preferenceRepository.findByUserId(user.getId())
                    .map(PreferenciaNotificacion::isEmailEnabled)
                    .orElse(true);
            if (!emailHabilitado) {
                return;
            }
            correoOutboxService.encolar(user.getEmail(), title, message, link);
        } catch (RuntimeException ex) {
            log.warn("No se pudo encolar el correo de la notificación para {}: {}",
                    user.getEmail(), ex.getMessage());
        }
    }

    private Long currentUserId() {
        String username = UtilidadesSeguridad.getCurrentUsername();
        return userRepository.findByUsername(username)
                .map(Usuario::getId)
                .orElseThrow(() -> new ExcepcionRecursoNoEncontrado("Usuario", "username", username));
    }

    private String truncate(String value, int max) {
        if (value == null) return null;
        return value.length() <= max ? value : value.substring(0, max);
    }
}
