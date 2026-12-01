package com.gestoracad.service;

import org.springframework.web.multipart.MultipartFile;

/**
 * Almacenamiento local de archivos adjuntos.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public interface ServicioArchivos {

    ArchivoGuardado guardar(MultipartFile file, String category);

    byte[] leer(String path);

    void eliminar(String path);

    record ArchivoGuardado(String originalName, String storedPath, String contentType, long size) {
    }
}
