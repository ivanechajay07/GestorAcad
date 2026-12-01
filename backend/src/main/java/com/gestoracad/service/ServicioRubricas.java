package com.gestoracad.service;

import com.gestoracad.dto.DtoRubricaEvaluacion;
import com.gestoracad.dto.DtoRubricaNota;
import com.gestoracad.dto.DtoRubricaNotaRequest;
import com.gestoracad.dto.DtoRubricaRequest;

/**
 * Contrato de rúbricas por evaluación y evaluación por competencias.
 * Todas las operaciones validan la propiedad de la sección para docentes y la
 * matrícula vigente para estudiantes.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public interface ServicioRubricas {

    DtoRubricaEvaluacion getTeacherRubric(Long evaluationId);

    DtoRubricaEvaluacion saveTeacherRubric(Long evaluationId, DtoRubricaRequest dto,
                                            String clientIp, String userAgent);

    DtoRubricaNota getStudentRubric(Long evaluationId, Long studentId);

    DtoRubricaNota saveStudentRubric(Long evaluationId, Long studentId, DtoRubricaNotaRequest dto,
                                     String clientIp, String userAgent);

    DtoRubricaNota getMyRubric(Long evaluationId);
}
