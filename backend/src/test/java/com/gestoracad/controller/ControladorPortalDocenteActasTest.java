package com.gestoracad.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Confirma que el docente ya no puede cerrar ni reabrir actas directamente:
 * solo el cierre administrativo firmado o una rectificación aprobada.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ControladorPortalDocenteActasTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser(username = "docente.actas", authorities = {"ROLE_DOCENTE"})
    void elCierreDirectoDelDocenteYaNoExiste() throws Exception {
        mockMvc.perform(post("/api/v1/portal/teacher/sections/{id}/act/close", 1L))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(username = "docente.actas", authorities = {"ROLE_DOCENTE"})
    void laReaperturaDirectaDelDocenteYaNoExiste() throws Exception {
        mockMvc.perform(post("/api/v1/portal/teacher/sections/{id}/act/reopen", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Corrección\"}"))
                .andExpect(status().isNotFound());
    }
}
