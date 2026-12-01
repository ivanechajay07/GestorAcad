package com.gestoracad.controller;

import com.gestoracad.config.ConfiguracionSeguridad;
import com.gestoracad.dto.DtoActa;
import com.gestoracad.dto.DtoPortalDocente;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.security.FiltroAutenticacionJwt;
import com.gestoracad.security.FiltroLimiteIntentosLogin;
import com.gestoracad.security.FiltroTokenMetricas;
import com.gestoracad.security.ProveedorTokenJwt;
import com.gestoracad.security.ServicioLimiteIntentos;
import com.gestoracad.service.ServicioPortalAcademico;
import com.gestoracad.service.ServicioPortalDocente;
import com.gestoracad.service.ServicioReportesPdf;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de los endpoints del portal docente y de la autorización por rol.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@WebMvcTest(controllers = {ControladorPortalDocente.class, ControladorPortalAcademico.class})
@Import({ConfiguracionSeguridad.class, ControladorPortalDocenteTest.FiltrosSeguridadTestConfig.class})
class ControladorPortalDocenteTest {

    private static final String TEACHER_USER = "docente.portal";
    private static final long SECTION_ID = 7L;

    @MockitoBean
    private ServicioPortalDocente portalDocenteService;

    @MockitoBean
    private ServicioPortalAcademico portalAcademicoService;

    @MockitoBean
    private ServicioReportesPdf reportPdfService;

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
    @WithMockUser(username = TEACHER_USER, authorities = {"ROLE_DOCENTE"})
    @DisplayName("GET /portal/teacher/summary devuelve 200 al docente autenticado")
    void teacherSummaryReturnsMockedDto() throws Exception {
        DtoPortalDocente dto = new DtoPortalDocente();
        dto.setCode("DOC-001");
        dto.setName("Docente de Prueba");

        DtoPortalDocente.Seccion section = new DtoPortalDocente.Seccion();
        section.setId(SECTION_ID);
        section.setCourseCode("IS-201");
        section.setSectionCode("A");
        dto.setSections(List.of(section));

        when(portalAcademicoService.getTeacherSummary()).thenReturn(dto);

        mockMvc.perform(get("/api/v1/portal/teacher/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.code").value("DOC-001"))
                .andExpect(jsonPath("$.data.sections.length()").value(1))
                .andExpect(jsonPath("$.data.sections[0].id").value(SECTION_ID));
    }

    @Test
    @WithMockUser(username = TEACHER_USER, authorities = {"ROLE_DOCENTE"})
    @DisplayName("GET /portal/teacher/sections/{id}/act devuelve 200 al docente")
    void sectionActaReturnsMockedDto() throws Exception {
        DtoActa acta = new DtoActa();
        acta.setSectionId(SECTION_ID);
        acta.setSectionCode("A");
        acta.setStatus("ABIERTA");
        when(portalDocenteService.getActa(SECTION_ID)).thenReturn(acta);

        mockMvc.perform(get("/api/v1/portal/teacher/sections/{id}/act", SECTION_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.sectionId").value(SECTION_ID))
                .andExpect(jsonPath("$.data.status").value("ABIERTA"));

        verify(portalDocenteService).getActa(SECTION_ID);
    }

    @Test
    @WithMockUser(username = "estudiante.portal", authorities = {"ROLE_ESTUDIANTE"})
    @DisplayName("Un usuario sin rol DOCENTE recibe 403 en el portal docente")
    void teacherEndpointsRejectForeignRole() throws Exception {
        mockMvc.perform(get("/api/v1/portal/teacher/summary"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/portal/teacher/sections/{id}/act", SECTION_ID))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("El portal docente exige autenticación")
    void teacherEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/portal/teacher/summary"))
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
