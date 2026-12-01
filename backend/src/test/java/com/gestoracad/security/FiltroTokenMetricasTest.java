package com.gestoracad.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas del token de servicio para el scraping de métricas.
 * Con {@code METRICS_TOKEN} configurado, solo la cabecera correcta concede
 * acceso; el token por query param se ignora.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "application.monitoring.metrics-token=metrics-secret-test")
class FiltroTokenMetricasTest {

    private static final String TOKEN = "metrics-secret-test";

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("El header correcto permite el scrape de Prometheus con 200")
    void headerCorrectoPermitePrometheus() throws Exception {
        mockMvc.perform(get("/actuator/prometheus")
                        .header(FiltroTokenMetricas.CABECERA_TOKEN, TOKEN))
                .andExpect(status().isOk())
                .andExpect(header().exists("Content-Type"));
    }

    @Test
    @DisplayName("El header correcto permite el endpoint de métricas con 200")
    void headerCorrectoPermiteMetricas() throws Exception {
        mockMvc.perform(get("/actuator/metrics")
                        .header(FiltroTokenMetricas.CABECERA_TOKEN, TOKEN))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Un token incorrecto devuelve 401")
    void headerIncorrectoRechazaAcceso() throws Exception {
        mockMvc.perform(get("/actuator/prometheus")
                        .header(FiltroTokenMetricas.CABECERA_TOKEN, "token-equivocado"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Sin cabecera el acceso a las métricas devuelve 401")
    void sinHeaderRechazaAcceso() throws Exception {
        mockMvc.perform(get("/actuator/prometheus"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("El token por query param no se acepta")
    void tokenPorQueryParamNoSeAcepta() throws Exception {
        mockMvc.perform(get("/actuator/prometheus").param(
                        FiltroTokenMetricas.CABECERA_TOKEN, TOKEN))
                .andExpect(status().isUnauthorized());
    }
}
