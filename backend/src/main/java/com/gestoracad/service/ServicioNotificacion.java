package com.gestoracad.service;

import com.gestoracad.dto.DtoNotificacionPersistente;
import com.gestoracad.entity.Docente;
import com.gestoracad.entity.Estudiante;

import java.util.List;

/**
 * Notificaciones persistentes de los portales.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public interface ServicioNotificacion {

    void notificarEstudiante(Estudiante student, String type, String title, String message, String link);

    void notificarDocente(Docente teacher, String type, String title, String message, String link);

    void notificarEstudiantesDeSeccion(Long sectionId, String type, String title, String message, String link);

    List<DtoNotificacionPersistente> getMyNotifications();

    long getMyUnreadCount();

    DtoNotificacionPersistente markRead(Long notificationId);

    void markAllRead();
}
