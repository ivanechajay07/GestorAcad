package com.gestoracad.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestoracad.config.ConfiguracionSeguridad;
import com.gestoracad.dto.DtoCambioNotaRequest;
import com.gestoracad.dto.DtoRectificacionActaRequest;
import com.gestoracad.dto.DtoResolucionSolicitudDocente;
import com.gestoracad.dto.DtoSolicitudDocente;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.security.FiltroAutenticacionJwt;
import com.gestoracad.security.FiltroLimiteIntentosLogin;
import com.gestoracad.security.FiltroTokenMetricas;
import com.gestoracad.security.ProveedorTokenJwt;
import com.gestoracad.security.ServicioLimiteIntentos;
import com.gestoracad.service.ServicioSolicitudesDocente;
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

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de la capa web de solicitudes docentes (cambios de nota, cierre de
 * acta y aprobación por coordinación).
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@WebMvcTest(controllers = ControladorSolicitudesDocente.class)
@Import({ConfiguracionSeguridad.class,
        ControladorSolicitudesDocenteTest.FiltrosSeguridadTestConfig.class})
class ControladorSolicitudesDocenteTest {

    private static final long EVALUATION_ID = 11L;
    private static final long STUDENT_ID = 21L;
    private static final long SECTION_ID = 31L;
    private static final long REQUEST_ID = 41L;

    @MockitoBean
    private ServicioSolicitudesDocente requestService;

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
    @WithMockUser(username = "docente.solicitudes", authorities = {"ROLE_DOCENTE"})
    @DisplayName("POST change-requests registra la solicitud de cambio de nota")
    void createGradeChangeReturnsRequest() throws Exception {
        DtoSolicitudDocente dto = solicitud(REQUEST_ID, "CAMBIO_NOTA");
        when(requestService.createGradeChange(eq(EVALUATION_ID), eq(STUDENT_ID),
                any(DtoCambioNotaRequest.class), any(), any())).thenReturn(dto);

        DtoCambioNotaRequest body = new DtoCambioNotaRequest();
        body.setNewScore(new BigDecimal("18.50"));
        body.setReason("Corrección de calificación");

        mockMvc.perform(post("/api/v1/portal/teacher/evaluations/{id}/students/{studentId}"
                        + "/change-requests", EVALUATION_ID, STUDENT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(REQUEST_ID))
                .andExpect(jsonPath("$.data.type").value("CAMBIO_NOTA"));

        verify(requestService).createGradeChange(eq(EVALUATION_ID), eq(STUDENT_ID),
                any(DtoCambioNotaRequest.class), any(), any());
    }

    @Test
    @WithMockUser(username = "docente.solicitudes", authorities = {"ROLE_DOCENTE"})
    @DisplayName("POST act-closure-requests registra la solicitud de cierre de acta")
    void createActaClosureRequestReturnsRequest() throws Exception {
        DtoSolicitudDocente dto = solicitud(REQUEST_ID, "CIERRE_ACTA");
        when(requestService.createActaClosureRequest(eq(SECTION_ID),
                any(DtoRectificacionActaRequest.class), any(), any())).thenReturn(dto);

        DtoRectificacionActaRequest body = new DtoRectificacionActaRequest();
        body.setReason("Cierre del periodo");

        mockMvc.perform(post("/api/v1/portal/teacher/sections/{id}/act-closure-requests",
                        SECTION_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.type").value("CIERRE_ACTA"));
    }

    @Test
    @WithMockUser(username = "docente.solicitudes", authorities = {"ROLE_DOCENTE"})
    @DisplayName("GET docente-requests lista las solicitudes de la sección")
    void sectionRequestsReturnsList() throws Exception {
        when(requestService.getSectionRequests(SECTION_ID))
                .thenReturn(List.of(solicitud(REQUEST_ID, "RECTIFICACION_ACTA")));

        mockMvc.perform(get("/api/v1/portal/teacher/sections/{id}/docente-requests",
                        SECTION_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(REQUEST_ID));
    }

    @Test
    @WithMockUser(username = "docente.solicitudes", authorities = {"ROLE_DOCENTE"})
    @DisplayName("PUT coordinator/requests sin rol UNIVERSIDAD devuelve 403 y no llega al servicio")
    void resolveRequestRejectsForeignRole() throws Exception {
        DtoResolucionSolicitudDocente body = new DtoResolucionSolicitudDocente();
        body.setApprove(true);
        body.setResponse("Aprobado");

        mockMvc.perform(put("/api/v1/coordinator/requests/{id}", REQUEST_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isForbidden());

        verify(requestService, never()).resolveRequest(any(), any(), any(), any());
    }

    @Test
    @WithMockUser(username = "admin.universidad", authorities = {"ROLE_UNIVERSIDAD"})
    @DisplayName("PUT coordinator/requests con rol UNIVERSIDAD resuelve la solicitud")
    void resolveRequestAllowsUniversidadRole() throws Exception {
        DtoSolicitudDocente resolved = solicitud(REQUEST_ID, "CAMBIO_NOTA");
        resolved.setStatus("APROBADA");
        when(requestService.resolveRequest(eq(REQUEST_ID),
                any(DtoResolucionSolicitudDocente.class), any(), any())).thenReturn(resolved);

        DtoResolucionSolicitudDocente body = new DtoResolucionSolicitudDocente();
        body.setApprove(true);
        body.setResponse("Aprobado por coordinación");

        mockMvc.perform(put("/api/v1/coordinator/requests/{id}", REQUEST_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("APROBADA"));
    }

    private DtoSolicitudDocente solicitud(long id, String tipo) {
        DtoSolicitudDocente dto = new DtoSolicitudDocente();
        dto.setId(id);
        dto.setType(tipo);
        dto.setSectionId(SECTION_ID);
        dto.setStatus("PENDIENTE");
        return dto;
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
