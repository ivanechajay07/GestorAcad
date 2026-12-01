package com.gestoracad.controller;

import com.gestoracad.config.ConfiguracionSeguridad;
import com.gestoracad.dto.DtoArchivoDescarga;
import com.gestoracad.exception.ExcepcionRecursoNoEncontrado;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.security.FiltroAutenticacionJwt;
import com.gestoracad.security.FiltroLimiteIntentosLogin;
import com.gestoracad.security.FiltroTokenMetricas;
import com.gestoracad.security.ProveedorTokenJwt;
import com.gestoracad.security.ServicioLimiteIntentos;
import com.gestoracad.service.ServicioAccesoArchivos;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de la descarga autenticada de archivos adjuntos.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@WebMvcTest(controllers = ControladorArchivos.class)
@Import({ConfiguracionSeguridad.class,
        ControladorArchivosTest.FiltrosSeguridadTestConfig.class})
class ControladorArchivosTest {

    private static final long MATERIAL_ID = 7L;

    @MockitoBean
    private ServicioAccesoArchivos fileAccessService;

    @MockitoBean
    private ProveedorTokenJwt jwtTokenProvider;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private ServicioLimiteIntentos rateLimitService;

    @MockitoBean
    private RepositorioUsuario userRepository;

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser(username = "estudiante.archivos", authorities = {"ROLE_ESTUDIANTE"})
    @DisplayName("La descarga de un material autorizado devuelve 200 con el archivo")
    void materialDownloadReturnsFileWhenAuthorized() throws Exception {
        byte[] contenido = "contenido-pdf".getBytes();
        when(fileAccessService.getMaterialFile(MATERIAL_ID))
                .thenReturn(new DtoArchivoDescarga(contenido, "material.pdf", "application/pdf"));

        mockMvc.perform(get("/api/v1/files/materials/{id}", MATERIAL_ID))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().bytes(contenido))
                .andExpect(header().string("Content-Disposition",
                        containsString("material.pdf")));
    }

    @Test
    @WithMockUser(username = "estudiante.ajeno", authorities = {"ROLE_ESTUDIANTE"})
    @DisplayName("La descarga de un archivo ajeno responde 404 sin exponer el contenido")
    void materialDownloadRejectsForeignFile() throws Exception {
        when(fileAccessService.getMaterialFile(MATERIAL_ID))
                .thenThrow(new ExcepcionRecursoNoEncontrado("Material", "id", MATERIAL_ID));

        mockMvc.perform(get("/api/v1/files/materials/{id}", MATERIAL_ID))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("La descarga de archivos exige autenticación")
    void materialDownloadRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/files/materials/{id}", MATERIAL_ID))
                .andExpect(status().isUnauthorized());
    }

    @TestConfiguration
    static class FiltrosSeguridadTestConfig {

        @Bean
        FiltroAutenticacionJwt filtroAutenticacionJwt(ProveedorTokenJwt jwtTokenProvider,
                                                      UserDetailsService userDetailsService,
                                                      RepositorioUsuario userRepository) {
            return new FiltroAutenticacionJwt(jwtTokenProvider, userDetailsService, userRepository);
        }

        @Bean
        FiltroLimiteIntentosLogin filtroLimiteIntentosLogin(ServicioLimiteIntentos rateLimitService) {
            return new FiltroLimiteIntentosLogin(rateLimitService);
        }

        @Bean
        FiltroTokenMetricas filtroTokenMetricas() {
            return new FiltroTokenMetricas();
        }
    }
}
