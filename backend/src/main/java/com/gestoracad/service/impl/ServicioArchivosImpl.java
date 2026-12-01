package com.gestoracad.service.impl;

import com.gestoracad.exception.ExcepcionApi;
import com.gestoracad.exception.ExcepcionRecursoNoEncontrado;
import com.gestoracad.service.ServicioArchivos;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Almacenamiento local con validación de tamaño y extensión.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Service
public class ServicioArchivosImpl implements ServicioArchivos {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "pdf", "png", "jpg", "jpeg", "webp", "doc", "docx",
            "xls", "xlsx", "ppt", "pptx", "txt", "csv", "zip"
    );

    private final Path root;
    private final long maxFileSizeBytes;

    public ServicioArchivosImpl(
            @Value("${application.storage.upload-dir:uploads}") String uploadDir,
            @Value("${application.storage.max-file-size-bytes:10485760}") long maxFileSizeBytes) {
        this.root = Paths.get(uploadDir).toAbsolutePath().normalize();
        this.maxFileSizeBytes = maxFileSizeBytes;
    }

    @Override
    public ArchivoGuardado guardar(MultipartFile file, String category) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        if (file.getSize() > maxFileSizeBytes) {
            throw new ExcepcionApi("El archivo excede el tamaño máximo permitido (10 MB)");
        }

        String originalName = file.getOriginalFilename() == null
                ? "adjunto"
                : Paths.get(file.getOriginalFilename()).getFileName().toString();
        String extension = extensionOf(originalName);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new ExcepcionApi("El tipo de archivo no está permitido. Usa PDF, Office, imagen, TXT, CSV o ZIP.");
        }

        LocalDate now = LocalDate.now();
        String safeCategory = category == null || category.isBlank()
                ? "general"
                : category.replaceAll("[^A-Za-z0-9_-]", "");
        String storedName = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        Path directory = root.resolve(safeCategory)
                .resolve(String.valueOf(now.getYear()))
                .resolve(String.format("%02d", now.getMonthValue()));
        Path target = directory.resolve(storedName).normalize();
        if (!target.startsWith(root)) {
            throw new ExcepcionApi("Ruta de archivo inválida", HttpStatus.BAD_REQUEST);
        }

        try {
            Files.createDirectories(directory);
            try (InputStream input = file.getInputStream()) {
                Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            throw new ExcepcionApi("No se pudo guardar el archivo adjunto", HttpStatus.INTERNAL_SERVER_ERROR);
        }

        String contentType = file.getContentType();
        if (contentType == null || contentType.isBlank()) {
            contentType = "application/octet-stream";
        }
        String relativePath = root.relativize(target).toString().replace('\\', '/');
        return new ArchivoGuardado(originalName, relativePath, contentType, file.getSize());
    }

    @Override
    public byte[] leer(String path) {
        Path target = resolve(path);
        if (!Files.exists(target)) {
            throw new ExcepcionRecursoNoEncontrado("Archivo adjunto", "ruta", path);
        }
        try {
            return Files.readAllBytes(target);
        } catch (IOException ex) {
            throw new ExcepcionApi("No se pudo leer el archivo adjunto", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @Override
    public void eliminar(String path) {
        if (path == null || path.isBlank()) {
            return;
        }
        try {
            Files.deleteIfExists(resolve(path));
        } catch (IOException ignored) {
            // El archivo huérfano no debe bloquear la operación de negocio.
        }
    }

    private Path resolve(String path) {
        Path target = root.resolve(path).normalize();
        if (!target.startsWith(root)) {
            throw new ExcepcionApi("Ruta de archivo inválida", HttpStatus.BAD_REQUEST);
        }
        return target;
    }

    private String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            return "";
        }
        return name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
