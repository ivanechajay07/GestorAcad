package com.gestoracad.service;

import com.gestoracad.dto.DtoArchivoDescarga;

/**
 * Descarga segura de archivos adjuntos de los portales.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public interface ServicioAccesoArchivos {

    DtoArchivoDescarga getJustificationFile(Long justificationId);

    DtoArchivoDescarga getSubmissionFile(Long submissionId);

    DtoArchivoDescarga getMaterialFile(Long materialId);

    DtoArchivoDescarga getMessageFile(Long messageId);
}
