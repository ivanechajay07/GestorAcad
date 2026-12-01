package com.gestoracad.controller;

import com.gestoracad.config.ConfiguracionSeguridad;
import com.gestoracad.dto.DtoPlanCurso;
import com.gestoracad.dto.DtoPlanEstudio;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.security.FiltroAutenticacionJwt;
import com.gestoracad.security.FiltroLimiteIntentosLogin;
import com.gestoracad.security.FiltroTokenMetricas;
import com.gestoracad.security.ProveedorTokenJwt;
import com.gestoracad.security.ServicioLimiteIntentos;
import com.gestoracad.service.ServicioPlanEstudio;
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
 * Pruebas de la capa web de planes de estudio y malla curricular.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@WebMvcTest(controllers = ControladorPlanEstudio.class)
@Import({ConfiguracionSeguridad.class,
        ControladorPlanEstudioTest.FiltrosSeguridadTestConfig.class})
class ControladorPlanEstudioTest {

    private static final long PLAN_ID = 3L;

    @MockitoBean
    private ServicioPlanEstudio planService;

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
    @WithMockUser(username = "admin.planes", authorities = {"PLAN_VIEW"})
    @DisplayName("GET /study-plans lista los planes con permiso PLAN_VIEW")
    void getAllPlansReturnsList() throws Exception {
        DtoPlanEstudio plan = plan();
        when(planService.getAllPlans()).thenReturn(List.of(plan));

        mockMvc.perform(get("/api/v1/study-plans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].code").value("IS-2026"));
    }

    @Test
    @WithMockUser(username = "admin.planes", authorities = {"PLAN_VIEW"})
    @DisplayName("GET /study-plans/{id} devuelve el plan solicitado")
    void getPlanByIdReturnsPlan() throws Exception {
        when(planService.getPlanById(PLAN_ID)).thenReturn(plan());

        mockMvc.perform(get("/api/v1/study-plans/{id}", PLAN_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(PLAN_ID))
                .andExpect(jsonPath("$.data.name").value("Plan de Sistemas 2026"));
    }

    @Test
    @WithMockUser(username = "admin.planes", authorities = {"PLAN_VIEW"})
    @DisplayName("GET /study-plans/{id}/courses devuelve la malla curricular")
    void getPlanCoursesReturnsList() throws Exception {
        DtoPlanCurso curso = new DtoPlanCurso();
        curso.setId(8L);
        curso.setPlanId(PLAN_ID);
        curso.setCourseCode("IS-101");
        curso.setCourseName("Introducción a la Programación");
        curso.setCycle(1);
        when(planService.getPlanCourses(PLAN_ID)).thenReturn(List.of(curso));

        mockMvc.perform(get("/api/v1/study-plans/{id}/courses", PLAN_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].courseCode").value("IS-101"));
    }

    @Test
    @WithMockUser(username = "estudiante.planes", authorities = {"ROLE_ESTUDIANTE"})
    @DisplayName("Sin el permiso PLAN_VIEW la consulta de planes devuelve 403")
    void getAllPlansRejectsForeignAuthority() throws Exception {
        mockMvc.perform(get("/api/v1/study-plans"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/study-plans/{id}", PLAN_ID))
                .andExpect(status().isForbidden());
    }

    private DtoPlanEstudio plan() {
        DtoPlanEstudio plan = new DtoPlanEstudio();
        plan.setId(PLAN_ID);
        plan.setCareerId(1L);
        plan.setCode("IS-2026");
        plan.setName("Plan de Sistemas 2026");
        plan.setYear(2026);
        plan.setActive(true);
        return plan;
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
