package com.gestoracad.service;

import com.gestoracad.dto.DtoElegibilidadCurso;
import com.gestoracad.entity.Curso;
import com.gestoracad.entity.Docente;

/**
 * Evalúa la afinidad académica entre docentes y cursos para ordenar la
 * asignación y evitar docentes de áreas distintas en cursos específicos.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public interface ServicioElegibilidadDocente {

    DtoElegibilidadCurso evaluarCurso(Long courseId);

    /**
     * Valida la asignación. Solo bloquea cursos ESPECIFICO con malla cuando el
     * docente no coincide por facultad ni especialidad. Los cursos generales o
     * electivos y los cursos sin malla se permiten con advertencia.
     */
    void validarAsignacion(Docente teacher, Curso course);
}
