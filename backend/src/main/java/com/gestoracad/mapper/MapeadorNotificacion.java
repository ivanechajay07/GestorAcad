package com.gestoracad.mapper;

import com.gestoracad.dto.DtoNotificacionPersistente;
import com.gestoracad.entity.Notificacion;
import org.springframework.stereotype.Component;

/**
 * Mapper de notificaciones persistentes.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Component
public class MapeadorNotificacion {

    public DtoNotificacionPersistente toDto(Notificacion entity) {
        if (entity == null) {
            return null;
        }
        DtoNotificacionPersistente dto = new DtoNotificacionPersistente();
        dto.setId(entity.getId());
        dto.setType(entity.getType());
        dto.setTitle(entity.getTitle());
        dto.setMessage(entity.getMessage());
        dto.setLink(entity.getLink());
        dto.setRead(entity.isRead());
        dto.setCreatedAt(entity.getCreatedAt());
        dto.setReadAt(entity.getReadAt());
        return dto;
    }
}
