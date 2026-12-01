package com.gestoracad.service;

import com.gestoracad.dto.DtoPagoEstudiante;

import java.util.List;

/**
 * Servicio de gestión de pagos y obligaciones del estudiante.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public interface ServicioPagoEstudiante {

    List<DtoPagoEstudiante> listByStudent(Long studentId);

    DtoPagoEstudiante create(DtoPagoEstudiante dto, String clientIp, String userAgent);

    DtoPagoEstudiante update(Long id, DtoPagoEstudiante dto, String clientIp, String userAgent);

    void delete(Long id, String clientIp, String userAgent);
}
