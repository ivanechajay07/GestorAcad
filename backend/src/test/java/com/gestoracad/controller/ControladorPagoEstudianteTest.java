package com.gestoracad.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestoracad.config.ConfiguracionSeguridad;
import com.gestoracad.dto.DtoPagoEstudiante;
import com.gestoracad.security.FiltroAutenticacionJwt;
import com.gestoracad.security.FiltroLimiteIntentosLogin;
import com.gestoracad.security.FiltroTokenMetricas;
import com.gestoracad.security.ProveedorTokenJwt;
import com.gestoracad.security.ServicioLimiteIntentos;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.service.ServicioPagoEstudiante;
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
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de la capa web del CRUD administrativo de pagos.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@WebMvcTest(controllers = ControladorPagoEstudiante.class)
@Import({ConfiguracionSeguridad.class, ControladorPagoEstudianteTest.FiltrosSeguridadTestConfig.class})
class ControladorPagoEstudianteTest {

    @MockitoBean
    private ServicioPagoEstudiante paymentService;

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

    private DtoPagoEstudiante payment() {
        DtoPagoEstudiante dto = new DtoPagoEstudiante();
        dto.setId(5L);
        dto.setStudentId(1L);
        dto.setStudentCode("2023-010482");
        dto.setPeriodId(2L);
        dto.setPeriodCode("2026-II");
        dto.setConcept("Pensión noviembre 2026");
        dto.setAmount(new BigDecimal("450.00"));
        dto.setDueDate(LocalDate.of(2026, 11, 15));
        dto.setStatus("PENDIENTE");
        return dto;
    }

    @Test
    @WithMockUser(username = "admin.test", authorities = {"ESTUDIANTE_VIEW"})
    @DisplayName("GET /payments/student/{id} lista los pagos del estudiante")
    void listsPaymentsByStudent() throws Exception {
        when(paymentService.listByStudent(1L)).thenReturn(List.of(payment()));

        mockMvc.perform(get("/api/v1/payments/student/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].studentId").value(1))
                .andExpect(jsonPath("$.data[0].periodId").value(2))
                .andExpect(jsonPath("$.data[0].concept").value("Pensión noviembre 2026"));
    }

    @Test
    @WithMockUser(username = "usuario.test", authorities = {"ESTUDIANTE_EDIT"})
    @DisplayName("GET /payments/student/{id} exige el permiso ESTUDIANTE_VIEW")
    void listRejectsMissingViewPermission() throws Exception {
        mockMvc.perform(get("/api/v1/payments/student/1"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin.test", authorities = {"ESTUDIANTE_EDIT"})
    @DisplayName("POST /payments registra un pago")
    void createsPayment() throws Exception {
        when(paymentService.create(any(DtoPagoEstudiante.class), anyString(), anyString()))
                .thenReturn(payment());

        mockMvc.perform(post("/api/v1/payments")
                        .header("User-Agent", "JUnit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payment())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(5))
                .andExpect(jsonPath("$.data.status").value("PENDIENTE"));

        verify(paymentService).create(any(DtoPagoEstudiante.class), anyString(), anyString());
    }

    @Test
    @WithMockUser(username = "admin.test", authorities = {"ESTUDIANTE_EDIT"})
    @DisplayName("PUT /payments/{id} actualiza un pago")
    void updatesPayment() throws Exception {
        DtoPagoEstudiante paid = payment();
        paid.setStatus("PAGADO");
        when(paymentService.update(eq(5L), any(DtoPagoEstudiante.class), anyString(), anyString()))
                .thenReturn(paid);

        mockMvc.perform(put("/api/v1/payments/5")
                        .header("User-Agent", "JUnit")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(paid)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("PAGADO"));

        verify(paymentService).update(eq(5L), any(DtoPagoEstudiante.class), anyString(), anyString());
    }

    @Test
    @WithMockUser(username = "admin.test", authorities = {"ESTUDIANTE_EDIT"})
    @DisplayName("DELETE /payments/{id} desactiva un pago")
    void deletesPayment() throws Exception {
        mockMvc.perform(delete("/api/v1/payments/5")
                        .header("User-Agent", "JUnit"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(paymentService).delete(eq(5L), anyString(), anyString());
    }

    @Test
    @DisplayName("El módulo de pagos exige autenticación")
    void requiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/payments/student/1"))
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
