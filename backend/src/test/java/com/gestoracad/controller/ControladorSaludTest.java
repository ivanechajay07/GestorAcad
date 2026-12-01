package com.gestoracad.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ControladorSaludTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Debe responder pong exitosamente en /api/v1/health/ping")
    void testPingEndpoint() throws Exception {
        mockMvc.perform(get("/api/v1/health/ping")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").value("pong - Gestor Académico Virtual Activo"));
    }

    @Test
    @DisplayName("Debe responder diagnóstico del sistema en /api/v1/health")
    void testHealthEndpoint() throws Exception {
        mockMvc.perform(get("/api/v1/health")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.applicationName").value("gestoracad-backend"))
                .andExpect(jsonPath("$.data.currentPhase").value("FASE 1: Arquitectura, configuración inicial y análisis"))
                .andExpect(jsonPath("$.data.components.security.status").value("UP"));
    }

    @Test
    @DisplayName("El health de Actuator no falla por el correo opcional deshabilitado")
    void actuatorHealthDoesNotFailForDisabledMail() throws Exception {
        mockMvc.perform(get("/actuator/health")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @DisplayName("Debe bloquear con 401 un endpoint protegido no autenticado")
    void testUnauthorizedEndpoint() throws Exception {
        mockMvc.perform(get("/api/v1/academic/courses")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"));
    }

    @Test
    @DisplayName("Las sondas de disponibilidad de Actuator son públicas")
    void actuatorLivenessProbeIsPublic() throws Exception {
        mockMvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @DisplayName("Las métricas de Actuator requieren autenticación y rol Universidad")
    void actuatorMetricsRequiresUniversidadRole() throws Exception {
        mockMvc.perform(get("/actuator/metrics"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "docente.test", roles = "DOCENTE")
    @DisplayName("Un usuario autenticado sin rol Universidad no puede leer las métricas")
    void actuatorMetricsRejectsOtherRoles() throws Exception {
        mockMvc.perform(get("/actuator/metrics"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin.test", roles = "UNIVERSIDAD")
    @DisplayName("El rol Universidad puede leer las métricas de Actuator")
    void actuatorMetricsAllowsUniversidadRole() throws Exception {
        mockMvc.perform(get("/actuator/metrics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.names").isArray());
    }

    @Test
    @WithMockUser(username = "admin.test", roles = "UNIVERSIDAD")
    @DisplayName("El endpoint de Prometheus se expone solo al rol Universidad")
    void actuatorPrometheusAllowsUniversidadRole() throws Exception {
        mockMvc.perform(get("/actuator/prometheus"))
                .andExpect(status().isOk())
                .andExpect(header().exists("Content-Type"));
    }

    @Test
    @DisplayName("Las respuestas incluyen Permissions-Policy y Cross-Origin-Opener-Policy")
    void securityHeadersArePresent() throws Exception {
        mockMvc.perform(get("/api/v1/health/ping"))
                .andExpect(status().isOk())
                .andExpect(header().string("Permissions-Policy",
                        "geolocation=(), microphone=(), camera=()"))
                .andExpect(header().string("Cross-Origin-Opener-Policy", "same-origin"));
    }
}
