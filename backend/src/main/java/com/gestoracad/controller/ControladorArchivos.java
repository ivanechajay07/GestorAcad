package com.gestoracad.controller;

import com.gestoracad.dto.DtoArchivoDescarga;
import com.gestoracad.service.ServicioAccesoArchivos;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

/**
 * Descarga autenticada de archivos adjuntos.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@RestController
@RequestMapping("/api/v1/files")
@PreAuthorize("hasAnyRole('ESTUDIANTE','DOCENTE')")
@Tag(name = "Archivos adjuntos", description = "Descarga de materiales, entregas y sustentos")
public class ControladorArchivos {

    private final ServicioAccesoArchivos fileAccessService;

    public ControladorArchivos(ServicioAccesoArchivos fileAccessService) {
        this.fileAccessService = fileAccessService;
    }

    @GetMapping("/materials/{id}")
    @Operation(summary = "Descargar el archivo de un material")
    public ResponseEntity<byte[]> materialFile(@PathVariable Long id) {
        return download(fileAccessService.getMaterialFile(id));
    }

    @GetMapping("/submissions/{id}")
    @Operation(summary = "Descargar el archivo de una entrega")
    public ResponseEntity<byte[]> submissionFile(@PathVariable Long id) {
        return download(fileAccessService.getSubmissionFile(id));
    }

    @GetMapping("/justifications/{id}")
    @Operation(summary = "Descargar el sustento de una justificación")
    public ResponseEntity<byte[]> justificationFile(@PathVariable Long id) {
        return download(fileAccessService.getJustificationFile(id));
    }

    @GetMapping("/messages/{id}")
    @Operation(summary = "Descargar el adjunto de un mensaje")
    public ResponseEntity<byte[]> messageFile(@PathVariable Long id) {
        return download(fileAccessService.getMessageFile(id));
    }

    private ResponseEntity<byte[]> download(DtoArchivoDescarga file) {
        MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(file.contentType());
        } catch (RuntimeException ex) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.filename(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .cacheControl(CacheControl.noStore())
                .body(file.content());
    }
}
