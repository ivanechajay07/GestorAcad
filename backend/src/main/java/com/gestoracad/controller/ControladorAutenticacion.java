package com.gestoracad.controller;

import com.gestoracad.dto.DtoRespuestaApi;
import com.gestoracad.dto.DtoCambiarContrasena;
import com.gestoracad.dto.DtoConfirmarMfa;
import com.gestoracad.dto.DtoConfiguracionMfa;
import com.gestoracad.dto.DtoDeshabilitarMfa;
import com.gestoracad.dto.DtoEstadoMfa;
import com.gestoracad.dto.DtoSolicitudLogin;
import com.gestoracad.dto.DtoVerificarMfa;
import com.gestoracad.dto.DtoRestablecerContrasena;
import com.gestoracad.dto.DtoSolicitudRecuperacion;
import com.gestoracad.dto.DtoRespuestaLogin;
import com.gestoracad.dto.DtoSolicitudRefreshToken;
import com.gestoracad.dto.DtoActualizarPerfil;
import com.gestoracad.dto.DtoRespuestaUsuario;
import com.gestoracad.security.ProveedorTokenJwt;
import com.gestoracad.service.ServicioAutenticacion;
import com.gestoracad.service.ServicioMfa;
import com.gestoracad.service.ServicioUsuario;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/**
 * Controlador REST de autenticación.
 * Expone login, logout, perfil, cambio de contraseña, actualización de perfil y
 * el latido de presencia del usuario autenticado.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticación", description = "Endpoints de autenticación, login, logout, perfil y cambio de contraseña")
public class ControladorAutenticacion {

    private static final String REFRESH_COOKIE = "gestoracad_refresh";
    private static final String REFRESH_COOKIE_PATH = "/api/v1/auth";

    private final ServicioAutenticacion authService;
    private final ServicioMfa mfaService;
    private final ServicioUsuario userService;
    private final ProveedorTokenJwt jwtTokenProvider;

    @Value("${application.security.cookies.secure:false}")
    private boolean cookieSecure;

    public ControladorAutenticacion(ServicioAutenticacion authService,
                                    ServicioMfa mfaService,
                                    ServicioUsuario userService,
                                    ProveedorTokenJwt jwtTokenProvider) {
        this.authService = authService;
        this.mfaService = mfaService;
        this.userService = userService;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @PostMapping("/login")
    @Operation(summary = "Iniciar sesión", description = "Autentica al usuario con username o email y contraseña, retorna token JWT con roles y permisos y emite el refresh token en cookie HttpOnly")
    public ResponseEntity<DtoRespuestaApi<DtoRespuestaLogin>> login(
            @Valid @RequestBody DtoSolicitudLogin loginRequestDto,
            HttpServletRequest request) {
        DtoRespuestaLogin response = authService.login(loginRequestDto, request.getRemoteAddr(), request.getHeader(HttpHeaders.USER_AGENT));

        ResponseEntity.BodyBuilder builder = ResponseEntity.ok();
        if (StringUtils.hasText(response.getRefreshToken())) {
            builder.header(HttpHeaders.SET_COOKIE,
                    cookieRefresco(response.getRefreshToken(), response.getRefreshExpiresIn()));
        }
        String mensaje = Boolean.TRUE.equals(response.getMfaRequired())
                ? "Verificación MFA requerida"
                : "Inicio de sesión exitoso";
        return builder.body(DtoRespuestaApi.ok(response, mensaje));
    }

    @PostMapping("/mfa/verify")
    @Operation(summary = "Verificar desafío MFA", description = "Valida el token MFA y el código TOTP o de recuperación, y emite la sesión completa con cookie HttpOnly")
    public ResponseEntity<DtoRespuestaApi<DtoRespuestaLogin>> verifyMfa(
            @Valid @RequestBody DtoVerificarMfa verifyRequest,
            HttpServletRequest request) {
        DtoRespuestaLogin response = mfaService.verifyLogin(
                verifyRequest.getMfaToken(),
                verifyRequest.getCode(),
                request.getRemoteAddr(),
                request.getHeader(HttpHeaders.USER_AGENT));
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE,
                        cookieRefresco(response.getRefreshToken(), response.getRefreshExpiresIn()))
                .body(DtoRespuestaApi.ok(response, "Verificación MFA completada"));
    }

    @GetMapping("/mfa/status")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Consultar estado MFA", description = "Indica si la cuenta autenticada tiene MFA activo")
    public ResponseEntity<DtoRespuestaApi<DtoEstadoMfa>> mfaStatus(
            Authentication authentication,
            HttpServletRequest request) {
        DtoEstadoMfa estado = mfaService.status(resolveUsername(authentication, request));
        return ResponseEntity.ok(DtoRespuestaApi.ok(estado, "Estado MFA obtenido"));
    }

    @PostMapping("/mfa/setup")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Iniciar configuración MFA", description = "Genera un secreto TOTP pendiente y ocho códigos de recuperación de un solo uso")
    public ResponseEntity<DtoRespuestaApi<DtoConfiguracionMfa>> mfaSetup(
            Authentication authentication,
            HttpServletRequest request) {
        DtoConfiguracionMfa configuracion = mfaService.setup(resolveUsername(authentication, request));
        return ResponseEntity.ok(DtoRespuestaApi.ok(configuracion, "Configuración MFA generada"));
    }

    @PostMapping("/mfa/confirm")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Confirmar configuración MFA", description = "Activa MFA tras validar un código TOTP, manteniendo la sesión actual")
    public ResponseEntity<DtoRespuestaApi<DtoEstadoMfa>> mfaConfirm(
            @Valid @RequestBody DtoConfirmarMfa confirmRequest,
            Authentication authentication,
            HttpServletRequest request) {
        DtoEstadoMfa estado = mfaService.confirm(
                resolveUsername(authentication, request), confirmRequest.getCode());
        return ResponseEntity.ok(DtoRespuestaApi.ok(estado, "MFA activado correctamente"));
    }

    @PostMapping("/mfa/disable")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Desactivar MFA", description = "Exige contraseña y código TOTP o de recuperación; elimina el secreto, manteniendo la sesión actual")
    public ResponseEntity<DtoRespuestaApi<DtoEstadoMfa>> mfaDisable(
            @Valid @RequestBody DtoDeshabilitarMfa disableRequest,
            Authentication authentication,
            HttpServletRequest request) {
        DtoEstadoMfa estado = mfaService.disable(
                resolveUsername(authentication, request),
                disableRequest.getPassword(),
                disableRequest.getCode());
        return ResponseEntity.ok(DtoRespuestaApi.ok(estado, "MFA desactivado correctamente"));
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Solicitar recuperación de contraseña", description = "Genera un token de un solo uso y envía por correo el enlace de restablecimiento. La respuesta es siempre genérica")
    public ResponseEntity<DtoRespuestaApi<Void>> forgotPassword(
            @Valid @RequestBody DtoSolicitudRecuperacion recoveryRequest,
            HttpServletRequest request) {
        authService.requestPasswordReset(recoveryRequest.getEmail(), request.getRemoteAddr(), request.getHeader(HttpHeaders.USER_AGENT));
        return ResponseEntity.ok(DtoRespuestaApi.ok(null,
                "Si el correo está registrado, recibirás las instrucciones para restablecer tu contraseña."));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Restablecer contraseña", description = "Consume un token de un solo uso y actualiza la contraseña aplicando la política institucional")
    public ResponseEntity<DtoRespuestaApi<Void>> resetPassword(
            @Valid @RequestBody DtoRestablecerContrasena resetRequest,
            HttpServletRequest request) {
        authService.restablecerContrasena(resetRequest.getToken(), resetRequest.getNuevaContrasena(),
                request.getRemoteAddr(), request.getHeader(HttpHeaders.USER_AGENT));
        return ResponseEntity.ok(DtoRespuestaApi.ok(null, "Contraseña restablecida correctamente"));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Renovar token de acceso", description = "Valida el token de refresco del body o de la cookie HttpOnly, lo rota y emite un nuevo par de tokens JWT")
    public ResponseEntity<DtoRespuestaApi<DtoRespuestaLogin>> refresh(
            @RequestBody(required = false) DtoSolicitudRefreshToken refreshRequest,
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshCookie,
            HttpServletRequest request) {
        String refreshToken = refreshRequest != null && StringUtils.hasText(refreshRequest.getRefreshToken())
                ? refreshRequest.getRefreshToken()
                : refreshCookie;
        DtoRespuestaLogin response = authService.refresh(refreshToken, request.getRemoteAddr(), request.getHeader(HttpHeaders.USER_AGENT));
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookieRefresco(response.getRefreshToken(), response.getRefreshExpiresIn()))
                .body(DtoRespuestaApi.ok(response, "Token renovado correctamente"));
    }

    @PostMapping("/logout")
    @Operation(summary = "Cerrar sesión", description = "Cierra la sesión del usuario autenticado, revoca el token de refresco del body o de la cookie y elimina la cookie")
    public ResponseEntity<DtoRespuestaApi<Void>> logout(
            Authentication authentication,
            @RequestBody(required = false) DtoSolicitudRefreshToken refreshRequest,
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshCookie,
            HttpServletRequest request) {
        String refreshToken = refreshRequest != null && StringUtils.hasText(refreshRequest.getRefreshToken())
                ? refreshRequest.getRefreshToken()
                : refreshCookie;
        if (StringUtils.hasText(refreshToken)) {
            authService.revocarTokenRefresco(refreshToken);
        }
        if (authentication != null && authentication.isAuthenticated()) {
            authService.logout(authentication.getName(), request.getRemoteAddr(), request.getHeader(HttpHeaders.USER_AGENT));
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookieRefrescoExpirada())
                .body(DtoRespuestaApi.ok(null, "Sesión cerrada correctamente"));
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Obtener perfil del usuario autenticado", description = "Devuelve el perfil, roles y permisos del usuario del token JWT actual")
    public ResponseEntity<DtoRespuestaApi<DtoRespuestaUsuario>> getCurrentUser(Authentication authentication, HttpServletRequest request) {
        String username = resolveUsername(authentication, request);
        DtoRespuestaUsuario user = userService.getUserByUsername(username);
        return ResponseEntity.ok(DtoRespuestaApi.ok(user, "Perfil obtenido correctamente"));
    }

    @PostMapping("/change-password")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Cambiar contraseña", description = "Permite al usuario autenticado cambiar su contraseña validando la contraseña actual")
    public ResponseEntity<DtoRespuestaApi<Void>> changePassword(
            @Valid @RequestBody DtoCambiarContrasena changePasswordDto,
            Authentication authentication,
            HttpServletRequest request) {
        String username = resolveUsername(authentication, request);
        userService.changePassword(username, changePasswordDto, request.getRemoteAddr(), request.getHeader(HttpHeaders.USER_AGENT));
        return ResponseEntity.ok(DtoRespuestaApi.ok(null, "Contraseña actualizada correctamente"));
    }

    @PutMapping("/profile")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Actualizar perfil propio", description = "Permite al usuario autenticado actualizar sus datos personales y avatar")
    public ResponseEntity<DtoRespuestaApi<DtoRespuestaUsuario>> updateProfile(
            @Valid @RequestBody DtoActualizarPerfil updateDto,
            Authentication authentication,
            HttpServletRequest request) {
        String username = resolveUsername(authentication, request);
        DtoRespuestaUsuario updated = userService.updateOwnProfile(username, updateDto, request.getRemoteAddr());
        return ResponseEntity.ok(DtoRespuestaApi.ok(updated, "Perfil actualizado correctamente"));
    }

    @PostMapping("/heartbeat")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Latido de presencia", description = "Actualiza la última conexión del usuario autenticado")
    public ResponseEntity<DtoRespuestaApi<Void>> heartbeat(Authentication authentication, HttpServletRequest request) {
        String username = resolveUsername(authentication, request);
        authService.heartbeat(username);
        return ResponseEntity.ok(DtoRespuestaApi.ok(null, "OK"));
    }

    private String cookieRefresco(String token, Long refreshExpiresIn) {
        long maxAgeMs = refreshExpiresIn == null || refreshExpiresIn <= 0
                ? jwtTokenProvider.getRefreshExpirationMs()
                : refreshExpiresIn;
        return ResponseCookie.from(REFRESH_COOKIE, token)
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Strict")
                .path(REFRESH_COOKIE_PATH)
                .maxAge(Duration.ofMillis(maxAgeMs))
                .build()
                .toString();
    }

    private String cookieRefrescoExpirada() {
        return ResponseCookie.from(REFRESH_COOKIE, "")
                .httpOnly(true)
                .secure(cookieSecure)
                .sameSite("Strict")
                .path(REFRESH_COOKIE_PATH)
                .maxAge(Duration.ZERO)
                .build()
                .toString();
    }

    private String resolveUsername(Authentication authentication, HttpServletRequest request) {
        String bearer = extractBearerToken(request);
        if (!bearer.isEmpty()) {
            return jwtTokenProvider.extractUsername(bearer);
        }
        return authentication.getName();
    }

    private String extractBearerToken(HttpServletRequest request) {
        String bearer = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (bearer != null && bearer.startsWith("Bearer ")) {
            return bearer.substring(7);
        }
        return "";
    }
}
