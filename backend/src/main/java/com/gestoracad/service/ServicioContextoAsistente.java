package com.gestoracad.service;

import com.gestoracad.dto.DtoRespuestaAsistente;

import java.util.Optional;

/**
 * Resuelve consultas del asistente con datos vivos y acotados al portal del
 * usuario autenticado (administrador, docente o estudiante).
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public interface ServicioContextoAsistente {

    /**
     * Intenta responder la pregunta con información real del portal actual.
     * Devuelve {@link Optional#empty()} cuando la consulta debe resolverse con
     * la base de conocimiento o con el proveedor GPT.
     */
    Optional<DtoRespuestaAsistente> answer(String question);

    /**
     * Contexto textual resumido para enriquecer el prompt del proveedor GPT.
     * Puede devolver {@code null} o una cadena vacía si no hay datos.
     */
    String describeLiveContext();
}
