package com.gestoracad.service.impl;

import com.gestoracad.audit.AccionAuditoria;
import com.gestoracad.dto.DtoRespuestaLogin;
import com.gestoracad.dto.DtoSolicitudLogin;
import com.gestoracad.entity.Permiso;
import com.gestoracad.entity.RecuperacionContrasena;
import com.gestoracad.entity.Rol;
import com.gestoracad.entity.Usuario;
import com.gestoracad.entity.UsuarioMfa;
import com.gestoracad.exception.ExcepcionApi;
import com.gestoracad.mapper.MapeadorUsuario;
import com.gestoracad.repository.RepositorioDocente;
import com.gestoracad.repository.RepositorioEstudiante;
import com.gestoracad.repository.RepositorioRecuperacionContrasena;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.repository.RepositorioUsuarioMfa;
import com.gestoracad.security.ProveedorTokenJwt;
import com.gestoracad.security.RegistroTokensRevocados;
import com.gestoracad.security.ServicioLimiteIntentos;
import com.gestoracad.security.ValidadorContrasenaSegura;
import com.gestoracad.service.ServicioAuditoria;
import com.gestoracad.service.ServicioAutenticacion;
import com.gestoracad.service.ServicioCorreo;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Implementación del servicio de autenticación.
 * Valida credenciales, aplica el bloqueo por intentos fallidos, emite los tokens
 * de acceso y de refresco con roles y permisos, rota los tokens de refresco y
 * registra el latido de presencia del usuario.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Service
public class ServicioAutenticacionImpl implements ServicioAutenticacion {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final Duration PASSWORD_RESET_TTL = Duration.ofMinutes(30);
    private static final int PASSWORD_RESET_TOKEN_BYTES = 32;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String MENSAJE_TOKEN_INVALIDO =
            "El enlace de recuperación no es válido o ha expirado. Solicita uno nuevo.";

    private final ProveedorTokenJwt jwtTokenProvider;
    private final RepositorioUsuario userRepository;
    private final RepositorioEstudiante studentRepository;
    private final RepositorioDocente teacherRepository;
    private final RepositorioRecuperacionContrasena passwordResetRepository;
    private final RepositorioUsuarioMfa mfaRepository;
    private final MapeadorUsuario userMapper;
    private final ServicioAuditoria auditService;
    private final PasswordEncoder passwordEncoder;
    private final RegistroTokensRevocados revokedTokens;
    private final ServicioCorreo mailService;
    private final ServicioLimiteIntentos rateLimitService;
    private final ValidadorContrasenaSegura passwordValidator = new ValidadorContrasenaSegura();

    @Value("${application.frontend-url:http://localhost:3010}")
    private String frontendUrl = "http://localhost:3010";

    @Value("${application.security.rate-limit.forgot.max-attempts:3}")
    private int forgotMaxAttempts = 3;

    @Value("${application.security.rate-limit.forgot.window-seconds:900}")
    private long forgotWindowSeconds = 900;

    public ServicioAutenticacionImpl(ProveedorTokenJwt jwtTokenProvider,
                                     RepositorioUsuario userRepository,
                                     RepositorioEstudiante studentRepository,
                                     RepositorioDocente teacherRepository,
                                     RepositorioRecuperacionContrasena passwordResetRepository,
                                     RepositorioUsuarioMfa mfaRepository,
                                     MapeadorUsuario userMapper,
                                     ServicioAuditoria auditService,
                                     PasswordEncoder passwordEncoder,
                                     RegistroTokensRevocados revokedTokens,
                                     ServicioCorreo mailService,
                                     ServicioLimiteIntentos rateLimitService) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.passwordResetRepository = passwordResetRepository;
        this.mfaRepository = mfaRepository;
        this.userMapper = userMapper;
        this.auditService = auditService;
        this.passwordEncoder = passwordEncoder;
        this.revokedTokens = revokedTokens;
        this.mailService = mailService;
        this.rateLimitService = rateLimitService;
    }

    @Override
    @Transactional(noRollbackFor = ExcepcionApi.class)
    public DtoRespuestaLogin login(DtoSolicitudLogin loginRequestDto, String clientIp, String userAgent) {
        String usernameOrEmail = loginRequestDto.getUsernameOrEmail().trim();
        Optional<Usuario> userOpt = findUser(usernameOrEmail);

        if (userOpt.isEmpty()) {
            auditService.log(usernameOrEmail, AccionAuditoria.LOGIN, "SEGURIDAD", "Intento de login con usuario inexistente: " + usernameOrEmail, "/api/v1/auth/login", "POST", clientIp, "FAILURE", userAgent, "tb_usuarios", null);
            throw new ExcepcionApi("Credenciales inválidas", HttpStatus.UNAUTHORIZED);
        }

        Usuario user = userOpt.get();

        if (!user.isActive()) {
            auditService.log(user.getUsername(), AccionAuditoria.LOGIN, "SEGURIDAD", "Intento de login a cuenta deshabilitada: " + user.getUsername(), "/api/v1/auth/login", "POST", clientIp, "FAILURE", userAgent, "tb_usuarios", user.getId());
            throw new ExcepcionApi("La cuenta está deshabilitada. Contacte al administrador.", HttpStatus.FORBIDDEN);
        }

        ensureInstitutionalProfileActive(user, "/api/v1/auth/login", clientIp, userAgent);

        if (isLocked(user)) {
            long minutes = remainingLockMinutes(user);
            String message = minutes > 0
                    ? "Cuenta bloqueada temporalmente por " + user.getFailedAttempts()
                        + " intentos fallidos. Intenta nuevamente en " + minutes
                        + (minutes == 1 ? " minuto." : " minutos.")
                    : "Cuenta bloqueada. Contacte al administrador.";
            auditService.log(user.getUsername(), AccionAuditoria.LOGIN, "SEGURIDAD", "Intento de login a cuenta bloqueada por intentos fallidos: " + user.getUsername(), "/api/v1/auth/login", "POST", clientIp, "FAILURE", userAgent, "tb_usuarios", user.getId());
            throw new ExcepcionApi(message, HttpStatus.LOCKED);
        }

        if (!passwordEncoder.matches(loginRequestDto.getPassword(), user.getPasswordHash())) {
            int attempts = registerFailedAttempt(user, clientIp, userAgent);
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                throw new ExcepcionApi(
                        "Cuenta bloqueada temporalmente por " + MAX_FAILED_ATTEMPTS
                                + " intentos fallidos. Intenta nuevamente en 15 minutos.",
                        HttpStatus.LOCKED);
            }
            throw new ExcepcionApi(
                    "Credenciales inválidas. Intento " + attempts + " de " + MAX_FAILED_ATTEMPTS
                            + ". Te quedan " + (MAX_FAILED_ATTEMPTS - attempts) + " intento(s).",
                    HttpStatus.UNAUTHORIZED);
        }

        boolean mfaEnabled = mfaRepository.findById(user.getId())
                .map(UsuarioMfa::isEnabled)
                .orElse(false);

        if (mfaEnabled) {
            // La contraseña es correcta, pero aún no se emiten tokens ni cookie:
            // el cliente debe completar el desafío MFA con un token efímero.
            user.setFailedAttempts(0);
            user.setLockedUntil(null);
            user.setAccountLocked(false);
            userRepository.save(user);

            DtoRespuestaLogin challenge = new DtoRespuestaLogin();
            challenge.setTokenType(null);
            challenge.setMfaRequired(true);
            challenge.setMfaToken(jwtTokenProvider.generateMfaToken(user.getUsername(), user.getTokenVersion()));

            auditService.log(user.getUsername(), AccionAuditoria.LOGIN, "SEGURIDAD",
                    "Desafío MFA emitido tras validar contraseña: " + user.getUsername(),
                    "/api/v1/auth/login", "POST", clientIp, "SUCCESS", userAgent,
                    "tb_usuarios", user.getId());
            SecurityContextHolder.clearContext();
            return challenge;
        }

        String accessToken = jwtTokenProvider.generateToken(user.getUsername(), user.getTokenVersion());
        String refreshToken = jwtTokenProvider.generateRefreshToken(user.getUsername(), user.getTokenVersion());

        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        user.setAccountLocked(false);
        user.setLastSeen(LocalDateTime.now());
        userRepository.save(user);

        DtoRespuestaLogin response = construirRespuesta(user, accessToken, refreshToken);

        auditService.log(user.getUsername(), AccionAuditoria.LOGIN, "SEGURIDAD", "Inicio de sesión exitoso: " + user.getUsername(), "/api/v1/auth/login", "POST", clientIp, "SUCCESS", userAgent, "tb_usuarios", user.getId());
        SecurityContextHolder.clearContext();
        return response;
    }

    @Override
    @Transactional
    public DtoRespuestaLogin refresh(String refreshToken, String clientIp, String userAgent) {
        if (refreshToken == null || refreshToken.isBlank()
                || !jwtTokenProvider.validateToken(refreshToken)
                || !ProveedorTokenJwt.TIPO_REFRESCO.equals(jwtTokenProvider.extractTipoToken(refreshToken))) {
            auditService.log("SISTEMA", AccionAuditoria.LOGIN, "SEGURIDAD", "Intento de renovación con token de refresco inválido", "/api/v1/auth/refresh", "POST", clientIp, "FAILURE", userAgent, "tb_usuarios", null);
            throw new ExcepcionApi("Token de refresco inválido o expirado", HttpStatus.UNAUTHORIZED);
        }

        String username = jwtTokenProvider.extractUsername(refreshToken);
        String jti = jwtTokenProvider.extractJti(refreshToken);

        if (revokedTokens.estaRevocado(jti)) {
            auditService.log(username, AccionAuditoria.LOGIN, "SEGURIDAD", "Intento de reutilizar un token de refresco revocado: " + username, "/api/v1/auth/refresh", "POST", clientIp, "FAILURE", userAgent, "tb_usuarios", null);
            throw new ExcepcionApi("Token de refresco revocado", HttpStatus.UNAUTHORIZED);
        }

        Usuario user = userRepository.findByUsernameWithRolesAndPermissions(username)
                .orElseThrow(() -> new ExcepcionApi("Token de refresco inválido", HttpStatus.UNAUTHORIZED));

        if (!user.isActive()) {
            auditService.log(username, AccionAuditoria.LOGIN, "SEGURIDAD", "Intento de renovación de una cuenta deshabilitada: " + username, "/api/v1/auth/refresh", "POST", clientIp, "FAILURE", userAgent, "tb_usuarios", user.getId());
            throw new ExcepcionApi("La cuenta está deshabilitada. Contacte al administrador.", HttpStatus.FORBIDDEN);
        }

        ensureInstitutionalProfileActive(user, "/api/v1/auth/refresh", clientIp, userAgent);

        Integer versionToken = jwtTokenProvider.extractVersion(refreshToken);
        if (versionToken == null || versionToken != user.getTokenVersion()) {
            auditService.log(username, AccionAuditoria.LOGIN, "SEGURIDAD",
                    "Intento de renovación con token de una versión revocada: " + username,
                    "/api/v1/auth/refresh", "POST", clientIp, "FAILURE", userAgent,
                    "tb_usuarios", user.getId());
            throw new ExcepcionApi("Token de refresco revocado: inicia sesión nuevamente", HttpStatus.UNAUTHORIZED);
        }

        // Rotación: el token usado queda revocado y se emite uno nuevo.
        revokedTokens.revocar(jti, jwtTokenProvider.extractExpiration(refreshToken).toInstant());

        String nuevoAcceso = jwtTokenProvider.generateToken(username, user.getTokenVersion());
        String nuevoRefresco = jwtTokenProvider.generateRefreshToken(username, user.getTokenVersion());
        DtoRespuestaLogin response = construirRespuesta(user, nuevoAcceso, nuevoRefresco);

        auditService.log(username, AccionAuditoria.LOGIN, "SEGURIDAD", "Token de acceso renovado correctamente: " + username, "/api/v1/auth/refresh", "POST", clientIp, "SUCCESS", userAgent, "tb_usuarios", user.getId());
        return response;
    }

    @Override
    @Transactional
    public DtoRespuestaLogin emitirSesion(String username, String clientIp, String userAgent) {
        Usuario user = userRepository.findByUsernameWithRolesAndPermissions(username)
                .orElseThrow(() -> new ExcepcionApi("Cuenta no encontrada", HttpStatus.UNAUTHORIZED));

        if (!user.isActive()) {
            auditService.log(username, AccionAuditoria.LOGIN, "SEGURIDAD",
                    "Intento de emitir sesión para una cuenta deshabilitada: " + username,
                    "/api/v1/auth/mfa/verify", "POST", clientIp, "FAILURE", userAgent,
                    "tb_usuarios", user.getId());
            throw new ExcepcionApi("La cuenta está deshabilitada. Contacte al administrador.", HttpStatus.FORBIDDEN);
        }

        ensureInstitutionalProfileActive(user, "/api/v1/auth/mfa/verify", clientIp, userAgent);

        String accessToken = jwtTokenProvider.generateToken(username, user.getTokenVersion());
        String refreshToken = jwtTokenProvider.generateRefreshToken(username, user.getTokenVersion());

        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        user.setAccountLocked(false);
        user.setLastSeen(LocalDateTime.now());
        userRepository.save(user);

        return construirRespuesta(user, accessToken, refreshToken);
    }

    @Override
    @Transactional
    public void logout(String username, String clientIp, String userAgent) {
        auditService.log(username, AccionAuditoria.LOGOUT, "SEGURIDAD", "Cierre de sesión: " + username, "/api/v1/auth/logout", "POST", clientIp, "SUCCESS", userAgent, "tb_usuarios", null);
        SecurityContextHolder.clearContext();
    }

    @Override
    public void revocarTokenRefresco(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank() || !jwtTokenProvider.validateToken(refreshToken)) {
            return;
        }
        if (ProveedorTokenJwt.TIPO_REFRESCO.equals(jwtTokenProvider.extractTipoToken(refreshToken))) {
            revokedTokens.revocar(jwtTokenProvider.extractJti(refreshToken),
                    jwtTokenProvider.extractExpiration(refreshToken).toInstant());
        }
    }

    @Override
    @Transactional
    public void heartbeat(String username) {
        userRepository.findByUsername(username).ifPresent(user -> {
            user.setLastSeen(LocalDateTime.now());
            userRepository.save(user);
        });
    }

    private DtoRespuestaLogin construirRespuesta(Usuario user, String accessToken, String refreshToken) {
        Set<String> roles = user.getRoles().stream().map(Rol::getName).collect(Collectors.toSet());
        Set<String> permissions = user.getRoles().stream()
                .flatMap(role -> role.getPermissions().stream())
                .map(Permiso::getName)
                .collect(Collectors.toSet());

        DtoRespuestaLogin response = new DtoRespuestaLogin();
        response.setToken(accessToken);
        response.setTokenType("Bearer");
        response.setExpiresIn(jwtTokenProvider.getJwtExpirationMs());
        response.setRefreshToken(refreshToken);
        response.setRefreshExpiresIn(jwtTokenProvider.getRefreshExpirationMs());
        response.setUser(userMapper.toDto(user));
        response.setRoles(roles);
        response.setPermissions(permissions);
        return response;
    }

    private Optional<Usuario> findUser(String usernameOrEmail) {
        String identifier = usernameOrEmail.toLowerCase(Locale.ROOT);
        Optional<Usuario> user = userRepository.findByUsername(usernameOrEmail);
        if (user.isEmpty()) {
            user = userRepository.findByEmail(identifier);
        }
        return user;
    }

    @Override
    @Transactional
    public void requestPasswordReset(String email, String clientIp, String userAgent) {
        String normalized = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);

        // Ventana deslizante por IP y por correo para frenar el email bombing.
        // Se evalúan ambas claves; si cualquiera supera el umbral se responde de
        // forma genérica sin crear token ni enviar correo.
        long windowMillis = Math.max(0L, forgotWindowSeconds) * 1000L;
        String ipKey = "forgot:ip:" + (clientIp == null ? "" : clientIp.trim());
        String emailKey = "forgot:email:" + normalized;
        boolean allowedByIp = rateLimitService.tryConsume(ipKey, forgotMaxAttempts, windowMillis);
        boolean allowedByEmail = rateLimitService.tryConsume(emailKey, forgotMaxAttempts, windowMillis);
        if (!allowedByIp || !allowedByEmail) {
            String maskedEmail = maskEmail(normalized);
            auditService.log(maskedEmail, AccionAuditoria.LOGIN, "SEGURIDAD",
                    "Solicitud de restablecimiento bloqueada por límite de solicitudes para "
                            + maskedEmail,
                    "/api/v1/auth/forgot-password", "POST", clientIp, "FAILURE", userAgent,
                    "tb_usuarios", null);
            return;
        }

        Optional<Usuario> user = normalized.isEmpty() ? Optional.empty() : userRepository.findByEmail(normalized);
        if (user.isEmpty()) {
            auditService.log(normalized, AccionAuditoria.LOGIN, "SEGURIDAD",
                    "Solicitud de restablecimiento para correo no registrado: " + normalized,
                    "/api/v1/auth/forgot-password", "POST", clientIp, "FAILURE", userAgent,
                    "tb_usuarios", null);
            return;
        }

        Usuario cuenta = user.get();
        LocalDateTime ahora = LocalDateTime.now();

        // Solo el token más reciente puede utilizarse: se invalidan los pendientes.
        passwordResetRepository.invalidarPendientes(cuenta.getId(), ahora);

        String token = generarTokenRecuperacion();
        RecuperacionContrasena registro = new RecuperacionContrasena();
        registro.setUsuario(cuenta);
        registro.setTokenHash(hashSha256(token));
        registro.setExpiraAt(ahora.plus(PASSWORD_RESET_TTL));
        registro.setCreatedAt(ahora);
        registro.setCreatedBy(cuenta.getUsername());
        passwordResetRepository.save(registro);

        String enlace = urlFrontend() + "/reset-password?token=" + token;
        boolean enviado = mailService.enviar(cuenta.getEmail(),
                "Recuperación de contraseña",
                "Recibimos una solicitud para restablecer tu contraseña. "
                        + "El enlace es válido durante 30 minutos y solo puede usarse una vez. "
                        + "Si no solicitaste este cambio, ignora este correo.",
                enlace);

        auditService.log(cuenta.getUsername(), AccionAuditoria.LOGIN, "SEGURIDAD",
                "Token de restablecimiento de contraseña generado"
                        + (enviado ? " y enviado por correo" : " (correo no enviado: SMTP no configurado)"),
                "/api/v1/auth/forgot-password", "POST", clientIp, "SUCCESS", userAgent,
                "tb_recuperacion_contrasena", registro.getId());
    }

    @Override
    @Transactional
    public void restablecerContrasena(String token, String nuevaContrasena,
                                      String clientIp, String userAgent) {
        if (token == null || token.isBlank()) {
            throw new ExcepcionApi(MENSAJE_TOKEN_INVALIDO, HttpStatus.BAD_REQUEST);
        }

        String hash = hashSha256(token);
        LocalDateTime ahora = LocalDateTime.now();
        RecuperacionContrasena registro = passwordResetRepository.findByTokenHashConUsuario(hash)
                .orElseThrow(() -> new ExcepcionApi(MENSAJE_TOKEN_INVALIDO, HttpStatus.BAD_REQUEST));

        if (registro.getUsadoAt() != null || registro.getExpiraAt() == null
                || !registro.getExpiraAt().isAfter(ahora)) {
            auditService.log(registro.getUsuario().getUsername(), AccionAuditoria.UPDATE, "SEGURIDAD",
                    "Intento de restablecimiento con token usado o expirado",
                    "/api/v1/auth/reset-password", "POST", clientIp, "FAILURE", userAgent,
                    "tb_recuperacion_contrasena", registro.getId());
            throw new ExcepcionApi(MENSAJE_TOKEN_INVALIDO, HttpStatus.BAD_REQUEST);
        }

        if (nuevaContrasena == null || nuevaContrasena.isBlank()
                || !passwordValidator.isValid(nuevaContrasena, null)) {
            auditService.log(registro.getUsuario().getUsername(), AccionAuditoria.UPDATE, "SEGURIDAD",
                    "Restablecimiento rechazado: la contraseña no cumple la política institucional",
                    "/api/v1/auth/reset-password", "POST", clientIp, "FAILURE", userAgent,
                    "tb_recuperacion_contrasena", registro.getId());
            throw new ExcepcionApi(
                    "La contraseña debe tener al menos 8 caracteres e incluir mayúscula, minúscula, número y símbolo.",
                    HttpStatus.BAD_REQUEST);
        }

        // Consumo atómico: evita que dos solicitudes concurrentes reutilicen el token.
        if (passwordResetRepository.marcarUsadoSiVigente(hash, ahora) == 0) {
            auditService.log(registro.getUsuario().getUsername(), AccionAuditoria.UPDATE, "SEGURIDAD",
                    "Intento de reutilización de token de restablecimiento",
                    "/api/v1/auth/reset-password", "POST", clientIp, "FAILURE", userAgent,
                    "tb_recuperacion_contrasena", registro.getId());
            throw new ExcepcionApi(MENSAJE_TOKEN_INVALIDO, HttpStatus.BAD_REQUEST);
        }

        Usuario cuenta = registro.getUsuario();
        cuenta.setPasswordHash(passwordEncoder.encode(nuevaContrasena));
        cuenta.setFailedAttempts(0);
        cuenta.setLockedUntil(null);
        cuenta.setAccountLocked(false);
        cuenta.setCredentialsExpired(false);
        // Revoca todos los access/refresh emitidos antes del restablecimiento.
        cuenta.setTokenVersion(cuenta.getTokenVersion() + 1);
        userRepository.save(cuenta);

        auditService.log(cuenta.getUsername(), AccionAuditoria.UPDATE, "SEGURIDAD",
                "Contraseña restablecida con token de un solo uso; tokens previos revocados",
                "/api/v1/auth/reset-password", "POST", clientIp, "SUCCESS", userAgent,
                "tb_usuarios", cuenta.getId());
    }

    private String generarTokenRecuperacion() {
        byte[] bytes = new byte[PASSWORD_RESET_TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hashSha256(String valor) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(valor.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no disponible", ex);
        }
    }

    private String urlFrontend() {
        String url = frontendUrl == null ? "" : frontendUrl.trim();
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    /**
     * Enmascara un correo para auditarlo sin exponer el valor completo
     * (por ejemplo {@code a***@gestoracad.edu}).
     */
    private String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return "(sin correo)";
        }
        int at = email.indexOf('@');
        if (at <= 0) {
            return "***";
        }
        String local = email.substring(0, at);
        String domain = email.substring(at);
        return local.charAt(0) + "***" + domain;
    }

    private void ensureInstitutionalProfileActive(Usuario user, String endpoint,
                                                  String clientIp, String userAgent) {
        var student = studentRepository.findByUserId(user.getId());
        if (student.isPresent() && !student.get().isActive()) {
            auditService.log(user.getUsername(), AccionAuditoria.LOGIN, "SEGURIDAD",
                    "Intento de acceso con ficha de estudiante desactivada: " + user.getUsername(),
                    endpoint, "POST", clientIp, "FAILURE", userAgent, "tb_estudiantes",
                    student.get().getId());
            throw new ExcepcionApi(
                    "Tu ficha de estudiante está desactivada. Contacta a la administración.",
                    HttpStatus.FORBIDDEN);
        }
        var teacher = teacherRepository.findByUserId(user.getId());
        if (teacher.isPresent() && !teacher.get().isActive()) {
            auditService.log(user.getUsername(), AccionAuditoria.LOGIN, "SEGURIDAD",
                    "Intento de acceso con ficha de docente desactivada: " + user.getUsername(),
                    endpoint, "POST", clientIp, "FAILURE", userAgent, "tb_docentes",
                    teacher.get().getId());
            throw new ExcepcionApi(
                    "Tu ficha de docente está desactivada. Contacta a la administración.",
                    HttpStatus.FORBIDDEN);
        }
    }

    private boolean isLocked(Usuario user) {
        LocalDateTime now = LocalDateTime.now();
        if (user.getLockedUntil() != null && !user.getLockedUntil().isAfter(now)) {
            user.setAccountLocked(false);
            user.setFailedAttempts(0);
            user.setLockedUntil(null);
            userRepository.save(user);
            return false;
        }
        return user.isAccountLocked()
                || (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now));
    }

    private long remainingLockMinutes(Usuario user) {
        if (user.getLockedUntil() == null) {
            return 0;
        }
        long seconds = Duration.between(LocalDateTime.now(), user.getLockedUntil()).getSeconds();
        return seconds <= 0 ? 0 : Math.max(1, (seconds + 59) / 60);
    }

    private int registerFailedAttempt(Usuario user, String clientIp, String userAgent) {
        int attempts = user.getFailedAttempts() + 1;
        user.setFailedAttempts(attempts);

        boolean shouldLock = attempts >= MAX_FAILED_ATTEMPTS;
        if (shouldLock) {
            user.setAccountLocked(true);
            user.setLockedUntil(LocalDateTime.now().plusMinutes(15));
        }
        userRepository.save(user);

        String description = shouldLock
                ? "Cuenta bloqueada tras " + attempts + " intentos fallidos: " + user.getUsername()
                : "Intento de login fallido (" + attempts + "/" + MAX_FAILED_ATTEMPTS + ") para: " + user.getUsername();

        auditService.log(user.getUsername(), AccionAuditoria.LOGIN, "SEGURIDAD", description, "/api/v1/auth/login", "POST", clientIp, "FAILURE", userAgent, "tb_usuarios", user.getId());
        return attempts;
    }
}
