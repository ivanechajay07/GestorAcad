package com.gestoracad.service;

import com.gestoracad.exception.ExcepcionApi;
import com.gestoracad.service.impl.ServicioArchivosImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ServicioArchivosImplTest {

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("Debe guardar y leer un archivo permitido")
    void savesAndReadsAllowedFile() {
        ServicioArchivosImpl service = new ServicioArchivosImpl(tempDir.toString(), 1024);
        MockMultipartFile file = new MockMultipartFile(
                "file", "sustento.pdf", "application/pdf",
                "contenido".getBytes(StandardCharsets.UTF_8));

        ServicioArchivos.ArchivoGuardado saved = service.guardar(file, "justificaciones");

        assertThat(saved).isNotNull();
        assertThat(saved.originalName()).isEqualTo("sustento.pdf");
        assertThat(saved.storedPath()).startsWith("justificaciones/");
        assertThat(Files.exists(tempDir.resolve(saved.storedPath()))).isTrue();
        assertThat(service.leer(saved.storedPath())).isEqualTo("contenido".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("Debe rechazar extensiones no permitidas y archivos demasiado grandes")
    void rejectsInvalidFiles() {
        ServicioArchivosImpl service = new ServicioArchivosImpl(tempDir.toString(), 3);
        MockMultipartFile executable = new MockMultipartFile(
                "file", "virus.exe", "application/octet-stream", new byte[]{1, 2, 3});
        MockMultipartFile large = new MockMultipartFile(
                "file", "nota.pdf", "application/pdf", new byte[]{1, 2, 3, 4});

        assertThatThrownBy(() -> service.guardar(executable, "materiales"))
                .isInstanceOf(ExcepcionApi.class)
                .hasMessageContaining("tipo de archivo");
        assertThatThrownBy(() -> service.guardar(large, "materiales"))
                .isInstanceOf(ExcepcionApi.class)
                .hasMessageContaining("tamaño máximo");
    }

    @Test
    @DisplayName("Debe bloquear rutas fuera del directorio de almacenamiento")
    void rejectsPathTraversal() {
        ServicioArchivosImpl service = new ServicioArchivosImpl(tempDir.toString(), 1024);

        assertThatThrownBy(() -> service.leer("../../secreto.txt"))
                .isInstanceOf(ExcepcionApi.class)
                .hasMessageContaining("Ruta de archivo inválida");
    }
}
