package com.gestoracad.dto;

/**
 * Archivo adjunto listo para descarga.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public record DtoArchivoDescarga(byte[] content, String filename, String contentType) {
}
