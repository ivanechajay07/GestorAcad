package com.gestoracad.service;

import com.gestoracad.dto.DtoEvaluacionDocente;
import com.gestoracad.dto.DtoEvaluacionDocenteRequest;

import java.util.List;

/**
 * Evaluación del desempeño docente.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public interface ServicioEvaluacionDocente {

    List<DtoEvaluacionDocente> getMyEvaluations();

    DtoEvaluacionDocente saveEvaluation(Long sectionId, DtoEvaluacionDocenteRequest dto,
                                        String clientIp, String userAgent);

    List<DtoEvaluacionDocente> getSectionEvaluations(Long sectionId);
}
