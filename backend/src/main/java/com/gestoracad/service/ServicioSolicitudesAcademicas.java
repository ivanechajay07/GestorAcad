package com.gestoracad.service;

import com.gestoracad.dto.DtoResolucionSolicitud;
import com.gestoracad.dto.DtoSolicitudAcademica;
import com.gestoracad.dto.DtoSolicitudRequest;

import java.util.List;

/**
 * Trámites y solicitudes académicas de los estudiantes.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public interface ServicioSolicitudesAcademicas {

    List<DtoSolicitudAcademica> getStudentRequests();

    DtoSolicitudAcademica create(DtoSolicitudRequest dto, String clientIp, String userAgent);

    DtoSolicitudAcademica cancel(Long requestId, String clientIp, String userAgent);

    List<DtoSolicitudAcademica> getAll(String status);

    DtoSolicitudAcademica resolve(Long requestId, DtoResolucionSolicitud dto,
                                  String clientIp, String userAgent);
}
