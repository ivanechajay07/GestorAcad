package com.gestoracad.service;

/**
 * Contrato del expediente académico: mantiene sincronizados los créditos
 * aprobados, el promedio ponderado y la condición del estudiante a partir de
 * las actas cerradas.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public interface ServicioExpedienteAcademico {

    /**
     * Recalcula desde cero el expediente de un estudiante usando únicamente
     * actas cerradas y detalles activos. Es idempotente.
     *
     * @param studentId identificador del estudiante
     */
    void recalcularEstudiante(Long studentId);

    /**
     * Recalcula el expediente de todos los estudiantes con detalles en el acta
     * de una sección.
     *
     * @param sectionId identificador de la sección
     */
    void recalcularPorSeccion(Long sectionId);
}
