package com.gestoracad.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestoracad.config.ConfiguracionSeguridad;
import com.gestoracad.dto.DtoConversacionMensaje;
import com.gestoracad.dto.DtoMensajeDirecto;
import com.gestoracad.dto.DtoMensajeRequest;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.security.FiltroAutenticacionJwt;
import com.gestoracad.security.FiltroLimiteIntentosLogin;
import com.gestoracad.security.FiltroTokenMetricas;
import com.gestoracad.security.ProveedorTokenJwt;
import com.gestoracad.security.ServicioLimiteIntentos;
import com.gestoracad.service.ServicioEventosMensajeria;
import com.gestoracad.service.ServicioMensajeria;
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

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de la capa web de mensajería directa.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@WebMvcTest(controllers = ControladorMensajeria.class)
@Import({ConfiguracionSeguridad.class,
        ControladorMensajeriaTest.FiltrosSeguridadTestConfig.class})
class ControladorMensajeriaTest {

    private static final long SECTION_ID = 15L;
    private static final long STUDENT_ID = 25L;
    private static final long MESSAGE_ID = 35L;

    @MockitoBean
    private ServicioMensajeria messagingService;

    @MockitoBean
    private ServicioEventosMensajeria eventService;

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
    @WithMockUser(username = "docente.mensajeria", authorities = {"ROLE_DOCENTE"})
    @DisplayName("GET teacher/sections/{id}/messages lista las conversaciones")
    void teacherConversationsReturnsList() throws Exception {
        DtoConversacionMensaje conversacion = new DtoConversacionMensaje();
        conversacion.setSectionId(SECTION_ID);
        conversacion.setStudentId(STUDENT_ID);
        conversacion.setStudentName("Lucía Vega");
        conversacion.setLastMessage("¿Cuándo es la entrega?");
        conversacion.setUnreadCount(2);
        when(messagingService.getTeacherConversations(SECTION_ID))
                .thenReturn(List.of(conversacion));

        mockMvc.perform(get("/api/v1/portal/teacher/sections/{id}/messages", SECTION_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].studentId").value(STUDENT_ID))
                .andExpect(jsonPath("$.data[0].unreadCount").value(2));
    }

    @Test
    @WithMockUser(username = "docente.mensajeria", authorities = {"ROLE_DOCENTE"})
    @DisplayName("POST teacher/sections/{id}/messages/{studentId} envía el mensaje")
    void sendTeacherMessageReturnsCreatedMessage() throws Exception {
        DtoMensajeDirecto mensaje = new DtoMensajeDirecto();
        mensaje.setId(MESSAGE_ID);
        mensaje.setSectionId(SECTION_ID);
        mensaje.setStudentId(STUDENT_ID);
        mensaje.setSenderRole("DOCENTE");
        mensaje.setContent("La entrega es el viernes.");
        when(messagingService.sendTeacherMessage(eq(SECTION_ID), eq(STUDENT_ID),
                any(DtoMensajeRequest.class))).thenReturn(mensaje);

        DtoMensajeRequest body = new DtoMensajeRequest();
        body.setContent("La entrega es el viernes.");

        mockMvc.perform(post("/api/v1/portal/teacher/sections/{id}/messages/{studentId}",
                        SECTION_ID, STUDENT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(MESSAGE_ID))
                .andExpect(jsonPath("$.data.content").value("La entrega es el viernes."));
    }

    @Test
    @DisplayName("La mensajería exige autenticación")
    void messagingRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/portal/teacher/sections/{id}/messages", SECTION_ID))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/portal/student/messages/{sectionId}/{teacherId}",
                        SECTION_ID, STUDENT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"Hola\"}"))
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
