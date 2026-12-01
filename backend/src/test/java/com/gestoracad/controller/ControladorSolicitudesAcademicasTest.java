package com.gestoracad.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestoracad.config.ConfiguracionSeguridad;
import com.gestoracad.dto.DtoResolucionSolicitud;
import com.gestoracad.dto.DtoSolicitudAcademica;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.security.FiltroAutenticacionJwt;
import com.gestoracad.security.FiltroLimiteIntentosLogin;
import com.gestoracad.security.FiltroTokenMetricas;
import com.gestoracad.security.ProveedorTokenJwt;
import com.gestoracad.security.ServicioLimiteIntentos;
import com.gestoracad.service.ServicioSolicitudesAcademicas;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas del endpoint administrativo de resolución de solicitudes académicas.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@WebMvcTest(controllers = ControladorSolicitudesAcademicas.class)
@Import({ConfiguracionSeguridad.class, ControladorSolicitudesAcademicasTest.FiltrosSeguridadTestConfig.class})
class ControladorSolicitudesAcademicasTest {

    private static final long REQUEST_ID = 5L;
    private static final long TARGET_SECTION_ID = 22L;

    @MockitoBean
    private ServicioSolicitudesAcademicas requestService;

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

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @WithMockUser(username = "admin.universidad", authorities = {"ROLE_UNIVERSIDAD"})
    @DisplayName("PUT /requests/{id} con targetSectionId llega al servicio y devuelve 200")
    void resolveRequestForwardsTargetSectionToService() throws Exception {
        DtoSolicitudAcademica resolved = new DtoSolicitudAcademica();
        resolved.setId(REQUEST_ID);
        resolved.setStatus("APROBADA");
        resolved.setTargetSectionId(TARGET_SECTION_ID);
        when(requestService.resolve(eq(REQUEST_ID), any(DtoResolucionSolicitud.class), any(), any()))
                .thenReturn(resolved);

        DtoResolucionSolicitud dto = new DtoResolucionSolicitud();
        dto.setStatus("APROBADA");
        dto.setResponse("Traslado aprobado");
        dto.setTargetSectionId(TARGET_SECTION_ID);

        mockMvc.perform(put("/api/v1/requests/{id}", REQUEST_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("APROBADA"))
                .andExpect(jsonPath("$.data.targetSectionId").value(TARGET_SECTION_ID));

        ArgumentCaptor<DtoResolucionSolicitud> captor = ArgumentCaptor.forClass(DtoResolucionSolicitud.class);
        verify(requestService).resolve(eq(REQUEST_ID), captor.capture(), any(), any());
        assertEquals(TARGET_SECTION_ID, captor.getValue().getTargetSectionId());
        assertEquals("APROBADA", captor.getValue().getStatus());
    }

    @Test
    @WithMockUser(username = "estudiante.portal", authorities = {"ROLE_ESTUDIANTE"})
    @DisplayName("Sin rol UNIVERSIDAD la resolución devuelve 403 y no llega al servicio")
    void resolveRequestRejectsForeignRole() throws Exception {
        DtoResolucionSolicitud dto = new DtoResolucionSolicitud();
        dto.setStatus("APROBADA");
        dto.setTargetSectionId(TARGET_SECTION_ID);

        mockMvc.perform(put("/api/v1/requests/{id}", REQUEST_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isForbidden());

        verify(requestService, org.mockito.Mockito.never())
                .resolve(any(), any(), any(), any());
    }

    @Test
    @DisplayName("La resolución de solicitudes exige autenticación")
    void resolveRequestRequiresAuthentication() throws Exception {
        mockMvc.perform(put("/api/v1/requests/{id}", REQUEST_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"APROBADA\"}"))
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
