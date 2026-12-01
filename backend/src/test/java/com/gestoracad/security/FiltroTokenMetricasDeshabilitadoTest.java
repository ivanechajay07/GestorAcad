package com.gestoracad.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifica que con {@code METRICS_TOKEN} vacío el header de métricas se ignora
 * y no concede ningún acceso.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FiltroTokenMetricasDeshabilitadoTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Con la propiedad vacía el header X-Metrics-Token no concede acceso")
    void tokenVacioNoConcedeAcceso() throws Exception {
        mockMvc.perform(get("/actuator/prometheus")
                        .header(FiltroTokenMetricas.CABECERA_TOKEN, "cualquier-valor"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/actuator/metrics")
                        .header(FiltroTokenMetricas.CABECERA_TOKEN, ""))
                .andExpect(status().isUnauthorized());
    }
}
