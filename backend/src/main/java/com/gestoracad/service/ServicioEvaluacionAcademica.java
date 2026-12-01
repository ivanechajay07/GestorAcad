package com.gestoracad.service;

import com.gestoracad.dto.DtoActa;
import com.gestoracad.dto.DtoAsistencia;
import com.gestoracad.dto.DtoCalificacion;
import com.gestoracad.dto.DtoEvaluacion;
import com.gestoracad.dto.DtoGuardarLibroNotas;
import com.gestoracad.dto.DtoLibroNotas;
import com.gestoracad.dto.DtoLibroNotasActualizado;

import java.time.LocalDate;
import java.util.List;

/**
 * Contrato de evaluación académica: evaluaciones, notas, asistencia y actas.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public interface ServicioEvaluacionAcademica {

    List<DtoEvaluacion> getEvaluations(Long sectionId);

    DtoEvaluacion createEvaluation(Long sectionId, DtoEvaluacion dto, String clientIp, String userAgent);

    DtoEvaluacion updateEvaluation(Long evaluationId, DtoEvaluacion dto, String clientIp, String userAgent);

    void deleteEvaluation(Long evaluationId, String clientIp, String userAgent);

    List<DtoCalificacion> getGrades(Long evaluationId);

    void saveGrades(Long evaluationId, List<DtoCalificacion> grades, String clientIp, String userAgent);

    DtoLibroNotas getGradebook(Long sectionId);

    DtoLibroNotasActualizado saveGradebook(Long sectionId, DtoGuardarLibroNotas dto,
                                           String clientIp, String userAgent);

    List<DtoAsistencia> getAttendance(Long sectionId, LocalDate date);

    void saveAttendance(Long sectionId, LocalDate date, List<DtoAsistencia> attendance, String clientIp, String userAgent);

    DtoActa getActa(Long sectionId);

    /**
     * Valida que el acta de la sección pueda cerrarse: debe estar abierta, tener
     * evaluaciones activas, pesos que sumen 100, estudiantes activos y una
     * calificación activa por cada estudiante y evaluación.
     *
     * @param sectionId identificador de la sección
     */
    void validateActaClosure(Long sectionId);

    /**
     * Bloquea cualquier modificación cuando el acta de la sección está cerrada.
     *
     * @param sectionId identificador de la sección
     */
    void validateActaOpen(Long sectionId);

    DtoActa closeActa(Long sectionId, String clientIp, String userAgent);

    DtoActa reopenActa(Long sectionId, String reason, String clientIp, String userAgent);
}
