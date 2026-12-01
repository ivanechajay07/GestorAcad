package com.gestoracad.controller;

import com.gestoracad.config.ConfiguracionSeguridad;
import com.gestoracad.dto.DtoPortalEstudiante;
import com.gestoracad.dto.DtoTrabajoCurso;
import com.gestoracad.security.FiltroAutenticacionJwt;
import com.gestoracad.security.FiltroLimiteIntentosLogin;
import com.gestoracad.security.FiltroTokenMetricas;
import com.gestoracad.security.ProveedorTokenJwt;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.security.ServicioLimiteIntentos;
import com.gestoracad.service.ServicioPortalAcademico;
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

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de la capa web del portal del estudiante y de sus reglas de acceso.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@WebMvcTest(controllers = ControladorPortalAcademico.class)
@Import({ConfiguracionSeguridad.class, ControladorPortalAcademicoTest.FiltrosSeguridadTestConfig.class})
class ControladorPortalAcademicoTest {

    private static final String STUDENT_USER = "estudiante.portal";

    @MockitoBean
    private ServicioPortalAcademico portalService;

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
    @WithMockUser(username = STUDENT_USER, authorities = {"ROLE_ESTUDIANTE"})
    @DisplayName("GET /portal/student/summary devuelve 200 con el resumen del estudiante")
    void studentSummaryReturnsMockedDto() throws Exception {
        DtoPortalEstudiante dto = new DtoPortalEstudiante();
        dto.setCode("2023-010482");
        dto.setFirstName("Lucía");
        dto.setLastName("Vega");
        dto.setPeriodCode("2026-II");

        DtoPortalEstudiante.Curso course = new DtoPortalEstudiante.Curso();
        course.setCourseCode("IS-101");
        course.setCourseName("Introducción a la Programación");
        course.setSectionId(15L);
        dto.setCourses(List.of(course));

        when(portalService.getStudentSummary()).thenReturn(dto);

        mockMvc.perform(get("/api/v1/portal/student/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.code").value("2023-010482"))
                .andExpect(jsonPath("$.data.periodCode").value("2026-II"))
                .andExpect(jsonPath("$.data.courses.length()").value(1))
                .andExpect(jsonPath("$.data.courses[0].sectionId").value(15));
    }

    @Test
    @WithMockUser(username = STUDENT_USER, authorities = {"ROLE_ESTUDIANTE"})
    @DisplayName("GET /portal/student/coursework devuelve 200 con materiales y tareas")
    void studentCourseworkReturnsMockedDto() throws Exception {
        when(portalService.getStudentCoursework()).thenReturn(new DtoTrabajoCurso());

        mockMvc.perform(get("/api/v1/portal/student/coursework"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.materials").isArray())
                .andExpect(jsonPath("$.data.tasks").isArray());
    }

    @Test
    @DisplayName("El resumen del estudiante exige autenticación")
    void studentSummaryRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/portal/student/summary"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "docente.portal", authorities = {"ROLE_DOCENTE"})
    @DisplayName("Un usuario sin rol ESTUDIANTE recibe 403 en el portal del estudiante")
    void studentSummaryRejectsForeignRole() throws Exception {
        mockMvc.perform(get("/api/v1/portal/student/summary"))
                .andExpect(status().isForbidden());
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
