package com.gestoracad.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestoracad.dto.DtoCambiarContrasena;
import com.gestoracad.dto.DtoRestablecerContrasena;
import com.gestoracad.dto.DtoSolicitudLogin;
import com.gestoracad.dto.DtoSolicitudRefreshToken;
import com.gestoracad.entity.RecuperacionContrasena;
import com.gestoracad.entity.Rol;
import com.gestoracad.repository.RepositorioRecuperacionContrasena;
import com.gestoracad.repository.RepositorioRol;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.repository.RepositorioUsuarioMfa;
import com.gestoracad.repository.RepositorioUsuarioMfaRecovery;
import com.gestoracad.entity.Usuario;
import com.gestoracad.security.Totp;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ControladorAutenticacionTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RepositorioRol roleRepository;

    @Autowired
    private RepositorioUsuario userRepository;

    @Autowired
    private RepositorioRecuperacionContrasena passwordResetRepository;

    @Autowired
    private RepositorioUsuarioMfa mfaRepository;

    @Autowired
    private RepositorioUsuarioMfaRecovery mfaRecoveryRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        if (!roleRepository.existsByName("ROLE_UNIVERSIDAD")) {
            roleRepository.save(new Rol("ROLE_UNIVERSIDAD", "Rol Universidad"));
        }
        Usuario user = userRepository.findByUsername("auth.test").orElseGet(() -> {
            Usuario newUser = new Usuario();
            newUser.setUsername("auth.test");
            newUser.setEmail("auth.test@gestoracad.edu");
            newUser.setFirstName("Auth");
            newUser.setLastName("Test");
            newUser.setActive(true);
            newUser.setRoles(Set.of(roleRepository.findByName("ROLE_UNIVERSIDAD").orElseThrow()));
            return newUser;
        });
        user.setPasswordHash(passwordEncoder.encode("ClaveSegura2026!"));
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        user.setAccountLocked(false);
        user.setActive(true);
        user.setTokenVersion(0);
        Usuario guardado = userRepository.save(user);

        // Aislamiento entre pruebas: cada test parte sin MFA y con token_version 0.
        mfaRecoveryRepository.deleteAll(mfaRecoveryRepository.findByUsuarioId(guardado.getId()));
        mfaRepository.findById(guardado.getId()).ifPresent(mfaRepository::delete);
    }

    @Test
    @DisplayName("Debe autenticar correctamente y devolver token JWT en POST /api/v1/auth/login")
    void testLoginSuccess() throws Exception {
        DtoSolicitudLogin loginRequestDto = new DtoSolicitudLogin();
        loginRequestDto.setUsernameOrEmail("auth.test");
        loginRequestDto.setPassword("ClaveSegura2026!");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequestDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.user.username").value("auth.test"))
                .andExpect(jsonPath("$.data.user.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.data.roles").isArray())
                .andExpect(jsonPath("$.data.permissions").isArray())
                .andExpect(cookie().exists("gestoracad_refresh"))
                .andExpect(cookie().httpOnly("gestoracad_refresh", true))
                .andExpect(cookie().path("gestoracad_refresh", "/api/v1/auth"))
                .andExpect(cookie().maxAge("gestoracad_refresh", 86400))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Strict")));
    }

    @Test
    @DisplayName("El refresh funciona solo con la cookie HttpOnly, sin token en el body")
    void testRefreshWithCookieOnly() throws Exception {
        MvcResult login = loginAsAuthTest();
        Cookie refreshCookie = login.getResponse().getCookie("gestoracad_refresh");
        assertNotNull(refreshCookie, "El login debe emitir la cookie de refresco");
        assertTrue(refreshCookie.isHttpOnly());

        mockMvc.perform(post("/api/v1/auth/refresh").cookie(refreshCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andExpect(cookie().exists("gestoracad_refresh"))
                .andExpect(cookie().httpOnly("gestoracad_refresh", true))
                .andExpect(cookie().path("gestoracad_refresh", "/api/v1/auth"));
    }

    @Test
    @DisplayName("El refresh mantiene compatibilidad con el token enviado en el body")
    void testRefreshWithBodyTokenStillWorks() throws Exception {
        MvcResult login = loginAsAuthTest();
        String refreshToken = objectMapper.readTree(login.getResponse().getContentAsString())
                .path("data").path("refreshToken").asText();

        DtoSolicitudRefreshToken dto = new DtoSolicitudRefreshToken(refreshToken);
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(cookie().exists("gestoracad_refresh"));
    }

    @Test
    @DisplayName("El refresh sin token en body ni cookie devuelve 401")
    void testRefreshWithoutTokenReturnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/auth/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @WithMockUser(username = "auth.test")
    @DisplayName("El logout revoca el token de la cookie y la elimina con Max-Age=0")
    void testLogoutDeletesRefreshCookie() throws Exception {
        MvcResult login = loginAsAuthTest();
        Cookie refreshCookie = login.getResponse().getCookie("gestoracad_refresh");

        mockMvc.perform(post("/api/v1/auth/logout").cookie(refreshCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(cookie().maxAge("gestoracad_refresh", 0))
                .andExpect(cookie().value("gestoracad_refresh", ""));
    }

    @Test
    @DisplayName("El restablecimiento con token válido cambia la contraseña y el token no puede reutilizarse")
    void testResetPasswordWithValidToken() throws Exception {
        String token = "token-integracion-reset";
        RecuperacionContrasena registro = new RecuperacionContrasena();
        registro.setUsuario(userRepository.findByUsername("auth.test").orElseThrow());
        registro.setTokenHash(hashSha256(token));
        registro.setExpiraAt(LocalDateTime.now().plusMinutes(10));
        registro.setCreatedBy("auth.test");
        passwordResetRepository.save(registro);

        DtoRestablecerContrasena dto = new DtoRestablecerContrasena();
        dto.setToken(token);
        dto.setNuevaContrasena("NuevaClave2026!");

        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        Usuario actualizado = userRepository.findByUsername("auth.test").orElseThrow();
        assertTrue(passwordEncoder.matches("NuevaClave2026!", actualizado.getPasswordHash()));

        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("El restablecimiento con contraseña débil devuelve 400 y no consume el token")
    void testResetPasswordWithWeakPasswordFails() throws Exception {
        String token = "token-integracion-debil";
        RecuperacionContrasena registro = new RecuperacionContrasena();
        registro.setUsuario(userRepository.findByUsername("auth.test").orElseThrow());
        registro.setTokenHash(hashSha256(token));
        registro.setExpiraAt(LocalDateTime.now().plusMinutes(10));
        registro.setCreatedBy("auth.test");
        passwordResetRepository.save(registro);

        DtoRestablecerContrasena dto = new DtoRestablecerContrasena();
        dto.setToken(token);
        dto.setNuevaContrasena("debil");

        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest());

        RecuperacionContrasena sinUsar = passwordResetRepository
                .findByTokenHashConUsuario(hashSha256(token)).orElseThrow();
        assertEquals(null, sinUsar.getUsadoAt(), "Una contraseña débil no debe consumir el token");
    }

    @Test
    @DisplayName("La solicitud de recuperación de una cuenta existente crea un token persistido")
    void testForgotPasswordCreatesTokenForKnownEmail() throws Exception {
        long antes = passwordResetRepository.count();

        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"auth.test@gestoracad.edu\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value(containsString("Si el correo está registrado")));

        assertTrue(passwordResetRepository.count() > antes,
                "La solicitud debe crear un registro de token de recuperación");
    }

    @Test
    @WithMockUser(username = "auth.test")
    @DisplayName("MFA: setup, confirm, status y login devuelve challenge sin tokens ni cookie")
    void testMfaSetupConfirmAndLoginChallenge() throws Exception {
        JsonNode configuracion = configurarMfa();
        String secreto = configuracion.path("secret").asText();
        assertEquals(8, configuracion.path("recoveryCodes").size());
        assertTrue(configuracion.path("otpauthUri").asText().startsWith("otpauth://totp/"));

        mockMvc.perform(get("/api/v1/auth/mfa/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(true));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest("ClaveSegura2026!"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mfaRequired").value(true))
                .andExpect(jsonPath("$.data.mfaToken").isNotEmpty())
                .andExpect(jsonPath("$.data.token").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.data.refreshToken").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(cookie().doesNotExist("gestoracad_refresh"));

        String mfaToken = iniciarLoginMfa();
        mockMvc.perform(post("/api/v1/auth/mfa/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mfaToken\":\"" + mfaToken + "\",\"code\":\""
                                + Totp.codigoActual(secreto) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.data.user.username").value("auth.test"))
                .andExpect(cookie().exists("gestoracad_refresh"))
                .andExpect(cookie().httpOnly("gestoracad_refresh", true));
    }

    @Test
    @WithMockUser(username = "auth.test")
    @DisplayName("MFA: un código de recuperación emite sesión una sola vez y no se reutiliza")
    void testMfaRecoveryCodeSingleUse() throws Exception {
        JsonNode configuracion = configurarMfa();
        String codigoRecuperacion = configuracion.path("recoveryCodes").get(0).asText();

        String primerToken = iniciarLoginMfa();
        mockMvc.perform(post("/api/v1/auth/mfa/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mfaToken\":\"" + primerToken + "\",\"code\":\""
                                + codigoRecuperacion + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty());

        String segundoToken = iniciarLoginMfa();
        mockMvc.perform(post("/api/v1/auth/mfa/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mfaToken\":\"" + segundoToken + "\",\"code\":\""
                                + codigoRecuperacion + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "auth.test")
    @DisplayName("MFA: cinco códigos incorrectos bloquean el desafío temporalmente")
    void testMfaLockoutAfterFiveFailedCodes() throws Exception {
        configurarMfa();
        String mfaToken = iniciarLoginMfa();

        for (int i = 0; i < 4; i++) {
            mockMvc.perform(post("/api/v1/auth/mfa/verify")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"mfaToken\":\"" + mfaToken + "\",\"code\":\"12345\"}"))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(post("/api/v1/auth/mfa/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mfaToken\":\"" + mfaToken + "\",\"code\":\"12345\"}"))
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.status").value(423));

        mockMvc.perform(post("/api/v1/auth/mfa/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mfaToken\":\"" + mfaToken + "\",\"code\":\"12345\"}"))
                .andExpect(status().isLocked());
    }

    @Test
    @WithMockUser(username = "auth.test")
    @DisplayName("MFA: disable exige contraseña correcta y código válido, y permite volver al login normal")
    void testMfaDisable() throws Exception {
        JsonNode configuracion = configurarMfa();
        String secreto = configuracion.path("secret").asText();

        mockMvc.perform(post("/api/v1/auth/mfa/disable")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"Incorrecta2026!\",\"code\":\""
                                + Totp.codigoActual(secreto) + "\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/mfa/disable")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"ClaveSegura2026!\",\"code\":\""
                                + Totp.codigoActual(secreto) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(false));

        mockMvc.perform(get("/api/v1/auth/mfa/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(false));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest("ClaveSegura2026!"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(cookie().exists("gestoracad_refresh"));
    }

    @Test
    @DisplayName("MFA: el access token actual sigue autenticando tras confirmar y desactivar")
    void testMfaKeepsCurrentSessionAfterConfirmAndDisable() throws Exception {
        MvcResult login = loginAsAuthTest();
        String accessToken = objectMapper.readTree(login.getResponse().getContentAsString())
                .path("data").path("token").asText();

        MvcResult setup = mockMvc.perform(post("/api/v1/auth/mfa/setup")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andReturn();
        String secreto = objectMapper.readTree(setup.getResponse().getContentAsString())
                .path("data").path("secret").asText();

        mockMvc.perform(post("/api/v1/auth/mfa/confirm")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + Totp.codigoActual(secreto) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(true));

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("auth.test"));

        mockMvc.perform(post("/api/v1/auth/mfa/disable")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"ClaveSegura2026!\",\"code\":\""
                                + Totp.codigoActual(secreto) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(false));

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("auth.test"));
    }

    @Test
    @DisplayName("Cambiar la contraseña revoca el access y el refresh emitidos antes")
    void testTokenVersionRevokesPreviousTokens() throws Exception {
        MvcResult login = loginAsAuthTest();
        String accessToken = objectMapper.readTree(login.getResponse().getContentAsString())
                .path("data").path("token").asText();
        String refreshToken = objectMapper.readTree(login.getResponse().getContentAsString())
                .path("data").path("refreshToken").asText();

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("auth.test"));

        DtoCambiarContrasena cambio = new DtoCambiarContrasena();
        cambio.setCurrentPassword("ClaveSegura2026!");
        cambio.setNewPassword("NuevaClave2026!");
        mockMvc.perform(post("/api/v1/auth/change-password")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cambio)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new DtoSolicitudRefreshToken(refreshToken))))
                .andExpect(status().isUnauthorized());

        MvcResult nuevoLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest("NuevaClave2026!"))))
                .andExpect(status().isOk())
                .andReturn();
        String nuevoAccess = objectMapper.readTree(nuevoLogin.getResponse().getContentAsString())
                .path("data").path("token").asText();

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + nuevoAccess))
                .andExpect(status().isOk());
    }

    private JsonNode configurarMfa() throws Exception {
        MvcResult setup = mockMvc.perform(post("/api/v1/auth/mfa/setup"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.secret").isNotEmpty())
                .andExpect(jsonPath("$.data.recoveryCodes.length()").value(8))
                .andReturn();
        String secreto = objectMapper.readTree(setup.getResponse().getContentAsString())
                .path("data").path("secret").asText();

        mockMvc.perform(post("/api/v1/auth/mfa/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + Totp.codigoActual(secreto) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(true));

        return objectMapper.readTree(setup.getResponse().getContentAsString()).path("data");
    }

    private String iniciarLoginMfa() throws Exception {
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest("ClaveSegura2026!"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.mfaRequired").value(true))
                .andReturn();
        return objectMapper.readTree(login.getResponse().getContentAsString())
                .path("data").path("mfaToken").asText();
    }

    private DtoSolicitudLogin loginRequest(String password) {
        DtoSolicitudLogin dto = new DtoSolicitudLogin();
        dto.setUsernameOrEmail("auth.test");
        dto.setPassword(password);
        return dto;
    }

    private MvcResult loginAsAuthTest() throws Exception {
        DtoSolicitudLogin loginRequestDto = new DtoSolicitudLogin();
        loginRequestDto.setUsernameOrEmail("auth.test");
        loginRequestDto.setPassword("ClaveSegura2026!");
        return mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequestDto)))
                .andExpect(status().isOk())
                .andReturn();
    }

    private String hashSha256(String valor) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(digest.digest(valor.getBytes(StandardCharsets.UTF_8)));
    }


    @Test
    @DisplayName("Debe rechazar con 401 cuando la contraseña es incorrecta")
    void testLoginBadPassword() throws Exception {
        DtoSolicitudLogin loginRequestDto = new DtoSolicitudLogin();
        loginRequestDto.setUsernameOrEmail("auth.test");
        loginRequestDto.setPassword("ClaveIncorrecta!");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequestDto)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("Debe rechazar con 401 cuando el usuario no existe")
    void testLoginUnknownUser() throws Exception {
        DtoSolicitudLogin loginRequestDto = new DtoSolicitudLogin();
        loginRequestDto.setUsernameOrEmail("usuario.inexistente");
        loginRequestDto.setPassword("ClaveSegura2026!");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequestDto)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    @DisplayName("Debe rechazar con 400 cuando faltan credenciales")
    void testLoginValidationFails() throws Exception {
        DtoSolicitudLogin invalidDto = new DtoSolicitudLogin();

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidDto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.validationErrors").exists());
    }

    @Test
    @DisplayName("Debe requerir autenticación para GET /api/v1/auth/me")
    void testGetCurrentUserUnauthenticated() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Debe bloquear la cuenta tras 5 intentos de login fallidos")
    void testAccountLockoutAfterFailedAttempts() throws Exception {
        for (int i = 0; i < 4; i++) {
            DtoSolicitudLogin attempt = new DtoSolicitudLogin();
            attempt.setUsernameOrEmail("auth.test");
            attempt.setPassword("ContrasegnaErronea" + i);

            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(attempt)))
                    .andExpect(status().isUnauthorized());
        }

        DtoSolicitudLogin fifthAttempt = new DtoSolicitudLogin();
        fifthAttempt.setUsernameOrEmail("auth.test");
        fifthAttempt.setPassword("ContrasegnaErroneaFinal");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(fifthAttempt)))
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.status").value(423))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("15 minutos")));

        DtoSolicitudLogin blockedAttempt = new DtoSolicitudLogin();
        blockedAttempt.setUsernameOrEmail("auth.test");
        blockedAttempt.setPassword("ClaveSegura2026!");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(blockedAttempt)))
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.status").value(423))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("minutos")));
    }

    @Test
    @DisplayName("Debe registrar la solicitud de recuperación sin revelar si el correo existe")
    void testForgotPassword() throws Exception {
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"correo.existente@gestoracad.edu\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @WithMockUser(username = "auth.test")
    @DisplayName("Debe devolver el perfil del usuario autenticado en GET /api/v1/auth/me")
    void testGetCurrentUserAuthenticated() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.username").value("auth.test"))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist());
    }

    @Test
    @DisplayName("Debe rechazar con 403 el login de una ficha de usuario inactiva")
    void testLoginInactiveUser() throws Exception {
        Usuario inactive = userRepository.findByUsername("auth.inactive").orElseGet(() -> {
            Usuario newUser = new Usuario();
            newUser.setUsername("auth.inactive");
            newUser.setEmail("auth.inactive@gestoracad.edu");
            newUser.setFirstName("Auth");
            newUser.setLastName("Inactivo");
            return newUser;
        });
        inactive.setPasswordHash(passwordEncoder.encode("ClaveSegura2026!"));
        inactive.setRoles(Set.of(roleRepository.findByName("ROLE_UNIVERSIDAD").orElseThrow()));
        inactive.setActive(false);
        userRepository.save(inactive);

        DtoSolicitudLogin loginRequestDto = new DtoSolicitudLogin();
        loginRequestDto.setUsernameOrEmail("auth.inactive");
        loginRequestDto.setPassword("ClaveSegura2026!");

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequestDto)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    @WithMockUser(username = "auth.test")
    @DisplayName("Debe cambiar la contraseña con la contraseña actual correcta")
    void testChangePasswordSuccess() throws Exception {
        DtoCambiarContrasena dto = new DtoCambiarContrasena();
        dto.setCurrentPassword("ClaveSegura2026!");
        dto.setNewPassword("NuevaClave2026!");

        mockMvc.perform(post("/api/v1/auth/change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        dto.setCurrentPassword("NuevaClave2026!");
        dto.setNewPassword("ClaveSegura2026!");
        mockMvc.perform(post("/api/v1/auth/change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "auth.test")
    @DisplayName("Debe rechazar el cambio de contraseña con la contraseña actual incorrecta")
    void testChangePasswordWrongCurrent() throws Exception {
        DtoCambiarContrasena dto = new DtoCambiarContrasena();
        dto.setCurrentPassword("ContrasegnaIncorrecta!");
        dto.setNewPassword("NuevaClave2026!");

        mockMvc.perform(post("/api/v1/auth/change-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }
}
