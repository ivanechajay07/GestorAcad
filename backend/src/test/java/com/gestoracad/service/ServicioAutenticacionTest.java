package com.gestoracad.service;

import com.gestoracad.dto.DtoRespuestaLogin;
import com.gestoracad.dto.DtoRespuestaUsuario;
import com.gestoracad.dto.DtoSolicitudLogin;
import com.gestoracad.audit.AccionAuditoria;
import com.gestoracad.entity.Permiso;
import com.gestoracad.entity.RecuperacionContrasena;
import com.gestoracad.entity.Rol;
import com.gestoracad.entity.Usuario;
import com.gestoracad.entity.UsuarioMfa;
import com.gestoracad.entity.Docente;
import com.gestoracad.entity.Estudiante;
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
import com.gestoracad.service.impl.ServicioAutenticacionImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.HexFormat;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias del servicio de autenticación (TDD).
 * Aíslan la lógica de negocio con Mockito para validar credenciales, bloqueo de
 * cuentas, auditoría y emisión de tokens sin depender de la base de datos.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@ExtendWith(MockitoExtension.class)
class ServicioAutenticacionTest {

    private static final String PASSWORD = "ClaveSegura2026!";
    private static final String HASH = "$2a$10$hashbcryptdeprueba";

    @Mock
    private ProveedorTokenJwt jwtTokenProvider;

    @Mock
    private RepositorioUsuario userRepository;

    @Mock
    private RepositorioEstudiante studentRepository;

    @Mock
    private RepositorioDocente teacherRepository;

    @Mock
    private RepositorioRecuperacionContrasena passwordResetRepository;

    @Mock
    private RepositorioUsuarioMfa mfaRepository;

    @Mock
    private MapeadorUsuario userMapper;

    @Mock
    private ServicioAuditoria auditService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private RegistroTokensRevocados revokedTokens;

    @Mock
    private ServicioCorreo mailService;

    @Spy
    private ServicioLimiteIntentos rateLimitService = new ServicioLimiteIntentos();

    @InjectMocks
    private ServicioAutenticacionImpl authService;

    private Usuario usuario;

    @BeforeEach
    void setUp() {
        Permiso permiso = new Permiso("USUARIO_VIEW", "USUARIO", "Ver usuarios");
        Rol rol = new Rol("ROLE_UNIVERSIDAD", "Rol base del sistema");
        rol.setPermissions(Set.of(permiso));

        usuario = new Usuario();
        usuario.setId(1L);
        usuario.setUsername("admin.rectoria");
        usuario.setEmail("admin@gestoracad.edu");
        usuario.setPasswordHash(HASH);
        usuario.setFirstName("Admin");
        usuario.setLastName("Rectoria");
        usuario.setActive(true);
        usuario.setRoles(Set.of(rol));
    }

    private DtoSolicitudLogin solicitud(String identificador, String password) {
        DtoSolicitudLogin dto = new DtoSolicitudLogin();
        dto.setUsernameOrEmail(identificador);
        dto.setPassword(password);
        return dto;
    }

    @Test
    @DisplayName("Login exitoso: emite token, roles y permisos, y reinicia los intentos fallidos")
    void loginExitosoEmiteTokenConAutorizaciones() {
        when(userRepository.findByUsername("admin.rectoria")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(true);
        when(jwtTokenProvider.generateToken("admin.rectoria", 0)).thenReturn("jwt-de-acceso");
        when(jwtTokenProvider.generateRefreshToken("admin.rectoria", 0)).thenReturn("jwt-de-refresco");
        when(jwtTokenProvider.getJwtExpirationMs()).thenReturn(3_600_000L);
        when(jwtTokenProvider.getRefreshExpirationMs()).thenReturn(604_800_000L);
        when(userMapper.toDto(usuario)).thenReturn(new DtoRespuestaUsuario());

        DtoRespuestaLogin respuesta = authService.login(solicitud("admin.rectoria", PASSWORD), "127.0.0.1", "JUnit");

        assertEquals("jwt-de-acceso", respuesta.getToken());
        assertEquals("jwt-de-refresco", respuesta.getRefreshToken());
        assertEquals("Bearer", respuesta.getTokenType());
        assertEquals(3_600_000L, respuesta.getExpiresIn());
        assertEquals(604_800_000L, respuesta.getRefreshExpiresIn());
        assertTrue(respuesta.getRoles().contains("ROLE_UNIVERSIDAD"));
        assertTrue(respuesta.getPermissions().contains("USUARIO_VIEW"));
        assertEquals(0, usuario.getFailedAttempts());
        verify(userRepository).save(usuario);
    }

    @Test
    @DisplayName("Contraseña incorrecta: incrementa el contador de intentos fallidos y devuelve 401")
    void passwordIncorrectaIncrementaIntentos() {
        when(userRepository.findByUsername("admin.rectoria")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(false);

        ExcepcionApi excepcion = assertThrows(ExcepcionApi.class,
                () -> authService.login(solicitud("admin.rectoria", PASSWORD), "127.0.0.1", "JUnit"));

        assertEquals(HttpStatus.UNAUTHORIZED, excepcion.getStatus());
        assertEquals(1, usuario.getFailedAttempts());
        verify(userRepository).save(usuario);
        verify(jwtTokenProvider, never()).generateToken(anyString(), anyInt());
    }

    @Test
    @DisplayName("Cuenta bloqueada: rechaza el acceso con 423 y muestra los minutos restantes")
    void cuentaBloqueadaRechazaAcceso() {
        usuario.setAccountLocked(true);
        usuario.setFailedAttempts(5);
        usuario.setLockedUntil(java.time.LocalDateTime.now().plusMinutes(12));
        when(userRepository.findByUsername("admin.rectoria")).thenReturn(Optional.of(usuario));

        ExcepcionApi excepcion = assertThrows(ExcepcionApi.class,
                () -> authService.login(solicitud("admin.rectoria", PASSWORD), "127.0.0.1", "JUnit"));

        assertEquals(HttpStatus.LOCKED, excepcion.getStatus());
        assertTrue(excepcion.getMessage().contains("12 minutos"));
        verify(passwordEncoder, never()).matches(anyString(), anyString());
    }

    @Test
    @DisplayName("El bloqueo temporal se libera automáticamente al cumplirse los 15 minutos")
    void bloqueoTemporalSeLiberaAutomaticamente() {
        usuario.setAccountLocked(true);
        usuario.setFailedAttempts(5);
        usuario.setLockedUntil(java.time.LocalDateTime.now().minusMinutes(1));
        when(userRepository.findByUsername("admin.rectoria")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(true);
        when(jwtTokenProvider.generateToken("admin.rectoria", 0)).thenReturn("jwt-de-acceso");
        when(jwtTokenProvider.generateRefreshToken("admin.rectoria", 0)).thenReturn("jwt-de-refresco");
        when(jwtTokenProvider.getJwtExpirationMs()).thenReturn(3_600_000L);
        when(jwtTokenProvider.getRefreshExpirationMs()).thenReturn(604_800_000L);
        when(userMapper.toDto(usuario)).thenReturn(new DtoRespuestaUsuario());

        DtoRespuestaLogin respuesta = authService.login(solicitud("admin.rectoria", PASSWORD), "127.0.0.1", "JUnit");

        assertNotNull(respuesta);
        assertFalse(usuario.isAccountLocked());
        assertEquals(0, usuario.getFailedAttempts());
        assertNull(usuario.getLockedUntil());
    }

    @Test
    @DisplayName("Login rechaza una ficha de estudiante desactivada con 403")
    void loginRechazaFichaEstudianteInactiva() {
        Estudiante student = new Estudiante();
        student.setId(20L);
        student.setActive(false);
        when(userRepository.findByUsername("admin.rectoria")).thenReturn(Optional.of(usuario));
        when(studentRepository.findByUserId(1L)).thenReturn(Optional.of(student));

        ExcepcionApi excepcion = assertThrows(ExcepcionApi.class,
                () -> authService.login(solicitud("admin.rectoria", PASSWORD), "127.0.0.1", "JUnit"));

        assertEquals(HttpStatus.FORBIDDEN, excepcion.getStatus());
        assertTrue(excepcion.getMessage().contains("ficha de estudiante está desactivada"));
        verify(passwordEncoder, never()).matches(anyString(), anyString());
        verify(jwtTokenProvider, never()).generateToken(anyString(), anyInt());
    }

    @Test
    @DisplayName("Login rechaza una ficha de docente desactivada con 403")
    void loginRechazaFichaDocenteInactiva() {
        Docente teacher = new Docente();
        teacher.setId(30L);
        teacher.setActive(false);
        when(userRepository.findByUsername("admin.rectoria")).thenReturn(Optional.of(usuario));
        when(teacherRepository.findByUserId(1L)).thenReturn(Optional.of(teacher));

        ExcepcionApi excepcion = assertThrows(ExcepcionApi.class,
                () -> authService.login(solicitud("admin.rectoria", PASSWORD), "127.0.0.1", "JUnit"));

        assertEquals(HttpStatus.FORBIDDEN, excepcion.getStatus());
        assertTrue(excepcion.getMessage().contains("ficha de docente está desactivada"));
    }

    @Test
    @DisplayName("Refresh rechaza la renovación cuando la ficha está desactivada")
    void refreshRechazaFichaInactiva() {
        Estudiante student = new Estudiante();
        student.setId(20L);
        student.setActive(false);
        when(jwtTokenProvider.validateToken("refresh-inactivo")).thenReturn(true);
        when(jwtTokenProvider.extractTipoToken("refresh-inactivo"))
                .thenReturn(ProveedorTokenJwt.TIPO_REFRESCO);
        when(jwtTokenProvider.extractUsername("refresh-inactivo")).thenReturn("admin.rectoria");
        when(jwtTokenProvider.extractJti("refresh-inactivo")).thenReturn("jti-inactivo");
        when(revokedTokens.estaRevocado("jti-inactivo")).thenReturn(false);
        when(userRepository.findByUsernameWithRolesAndPermissions("admin.rectoria"))
                .thenReturn(Optional.of(usuario));
        when(studentRepository.findByUserId(1L)).thenReturn(Optional.of(student));

        ExcepcionApi excepcion = assertThrows(ExcepcionApi.class,
                () -> authService.refresh("refresh-inactivo", "127.0.0.1", "JUnit"));

        assertEquals(HttpStatus.FORBIDDEN, excepcion.getStatus());
        verify(jwtTokenProvider, never()).generateToken(anyString(), anyInt());
    }

    @Test
    @DisplayName("Solicitud de recuperación: crea token hasheado, invalida los previos y envía el correo")
    void solicitudRecuperacionCreaTokenYEnviaCorreo() {
        when(userRepository.findByEmail("admin@gestoracad.edu")).thenReturn(Optional.of(usuario));
        when(passwordResetRepository.save(any(RecuperacionContrasena.class))).thenAnswer(invocation -> {
            RecuperacionContrasena registro = invocation.getArgument(0);
            registro.setId(99L);
            return registro;
        });
        when(mailService.enviar(anyString(), anyString(), anyString(), anyString())).thenReturn(true);

        authService.requestPasswordReset("Admin@GestorAcad.edu", "127.0.0.1", "JUnit");

        verify(passwordResetRepository).invalidarPendientes(eq(1L), any(LocalDateTime.class));
        ArgumentCaptor<RecuperacionContrasena> captor = ArgumentCaptor.forClass(RecuperacionContrasena.class);
        verify(passwordResetRepository).save(captor.capture());
        RecuperacionContrasena registro = captor.getValue();

        assertEquals(usuario, registro.getUsuario());
        assertEquals(64, registro.getTokenHash().length());
        assertEquals("admin.rectoria", registro.getCreatedBy());
        assertTrue(registro.getExpiraAt().isAfter(LocalDateTime.now().plusMinutes(29)));
        assertNull(registro.getUsadoAt());

        ArgumentCaptor<String> enlaceCaptor = ArgumentCaptor.forClass(String.class);
        verify(mailService).enviar(eq("admin@gestoracad.edu"), eq("Recuperación de contraseña"),
                anyString(), enlaceCaptor.capture());
        String enlace = enlaceCaptor.getValue();
        assertTrue(enlace.startsWith("http://localhost:3010/reset-password?token="));
        String tokenEnClaro = enlace.substring(enlace.indexOf("token=") + 6);
        assertEquals(hashSha256(tokenEnClaro), registro.getTokenHash(),
                "Solo debe persistirse el hash SHA-256 del token");
        assertNotEquals(tokenEnClaro, registro.getTokenHash());
    }

    @Test
    @DisplayName("Solicitud de recuperación de un correo inexistente: responde genérico y no crea token ni envía correo")
    void solicitudRecuperacionCorreoInexistenteNoRevela() {
        when(userRepository.findByEmail("nadie@gestoracad.edu")).thenReturn(Optional.empty());

        authService.requestPasswordReset("nadie@gestoracad.edu", "127.0.0.1", "JUnit");

        verify(passwordResetRepository, never()).save(any(RecuperacionContrasena.class));
        verify(passwordResetRepository, never()).invalidarPendientes(any(), any());
        verify(mailService, never()).enviar(anyString(), anyString(), anyString(), anyString());
        verify(auditService).log(anyString(), any(), anyString(), anyString(), anyString(),
                anyString(), anyString(), anyString(), any(), any(), any());
    }

    @Test
    @DisplayName("forgot-password: 3 solicitudes pasan, la cuarta se bloquea y la ventana se reinicia")
    void solicitudRecuperacionAplicaLimiteYReiniciaVentana() throws Exception {
        ReflectionTestUtils.setField(authService, "forgotWindowSeconds", 1L);
        when(userRepository.findByEmail("admin@gestoracad.edu")).thenReturn(Optional.of(usuario));
        when(passwordResetRepository.save(any(RecuperacionContrasena.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(mailService.enviar(anyString(), anyString(), anyString(), anyString())).thenReturn(true);

        for (int i = 0; i < 3; i++) {
            authService.requestPasswordReset("Admin@GestorAcad.edu", "10.1.2.3", "JUnit");
        }

        verify(passwordResetRepository, times(3)).save(any(RecuperacionContrasena.class));
        verify(mailService, times(3)).enviar(anyString(), anyString(), anyString(), anyString());

        // Cuarta solicitud dentro de la ventana: ni token ni correo, auditoría enmascarada.
        authService.requestPasswordReset("admin@gestoracad.edu", "10.1.2.3", "JUnit");

        verify(passwordResetRepository, times(3)).save(any(RecuperacionContrasena.class));
        verify(mailService, times(3)).enviar(anyString(), anyString(), anyString(), anyString());
        verify(auditService).log(eq("a***@gestoracad.edu"), eq(AccionAuditoria.LOGIN),
                eq("SEGURIDAD"), contains("bloqueada"), eq("/api/v1/auth/forgot-password"),
                eq("POST"), eq("10.1.2.3"), eq("FAILURE"), eq("JUnit"),
                eq("tb_usuarios"), isNull());

        // Al expirar la ventana de 1 segundo vuelve a permitirse una solicitud.
        Thread.sleep(1100);
        authService.requestPasswordReset("admin@gestoracad.edu", "10.1.2.3", "JUnit");

        verify(passwordResetRepository, times(4)).save(any(RecuperacionContrasena.class));
        verify(mailService, times(4)).enviar(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Restablecimiento válido: consume el token, actualiza la contraseña y limpia intentos/bloqueo")
    void restablecimientoValidoActualizaContrasena() {
        String token = "token-valido-de-prueba";
        RecuperacionContrasena registro = registroToken(token, LocalDateTime.now().plusMinutes(10));
        registro.setId(77L);
        usuario.setFailedAttempts(4);
        usuario.setAccountLocked(true);
        usuario.setLockedUntil(LocalDateTime.now().plusMinutes(5));

        when(passwordResetRepository.findByTokenHashConUsuario(hashSha256(token))).thenReturn(Optional.of(registro));
        when(passwordResetRepository.marcarUsadoSiVigente(eq(hashSha256(token)), any(LocalDateTime.class))).thenReturn(1);
        when(passwordEncoder.encode("NuevaClave2026!")).thenReturn("hash-nuevo");

        authService.restablecerContrasena(token, "NuevaClave2026!", "127.0.0.1", "JUnit");

        assertEquals("hash-nuevo", usuario.getPasswordHash());
        assertEquals(0, usuario.getFailedAttempts());
        assertFalse(usuario.isAccountLocked());
        assertNull(usuario.getLockedUntil());
        assertEquals(1, usuario.getTokenVersion(),
                "El restablecimiento debe revocar los tokens emitidos antes");
        verify(userRepository).save(usuario);
        verify(passwordResetRepository).marcarUsadoSiVigente(eq(hashSha256(token)), any(LocalDateTime.class));
        verify(auditService).log(eq("admin.rectoria"), any(), eq("SEGURIDAD"), anyString(),
                eq("/api/v1/auth/reset-password"), eq("POST"), anyString(), eq("SUCCESS"), any(), any(), any());
    }

    @Test
    @DisplayName("Restablecimiento con token usado: falla con error genérico y no cambia la contraseña")
    void restablecimientoConTokenUsadoFalla() {
        String token = "token-usado";
        RecuperacionContrasena registro = registroToken(token, LocalDateTime.now().plusMinutes(10));
        registro.setUsadoAt(LocalDateTime.now().minusMinutes(1));
        when(passwordResetRepository.findByTokenHashConUsuario(hashSha256(token))).thenReturn(Optional.of(registro));

        ExcepcionApi excepcion = assertThrows(ExcepcionApi.class,
                () -> authService.restablecerContrasena(token, "NuevaClave2026!", "127.0.0.1", "JUnit"));

        assertEquals(HttpStatus.BAD_REQUEST, excepcion.getStatus());
        verify(passwordResetRepository, never()).marcarUsadoSiVigente(anyString(), any());
        verify(passwordEncoder, never()).encode(anyString());
        verify(userRepository, never()).save(any(Usuario.class));
    }

    @Test
    @DisplayName("Restablecimiento con token expirado: falla con error genérico")
    void restablecimientoConTokenExpiradoFalla() {
        String token = "token-expirado";
        RecuperacionContrasena registro = registroToken(token, LocalDateTime.now().minusSeconds(1));
        when(passwordResetRepository.findByTokenHashConUsuario(hashSha256(token))).thenReturn(Optional.of(registro));

        ExcepcionApi excepcion = assertThrows(ExcepcionApi.class,
                () -> authService.restablecerContrasena(token, "NuevaClave2026!", "127.0.0.1", "JUnit"));

        assertEquals(HttpStatus.BAD_REQUEST, excepcion.getStatus());
        verify(passwordResetRepository, never()).marcarUsadoSiVigente(anyString(), any());
        verify(userRepository, never()).save(any(Usuario.class));
    }

    @Test
    @DisplayName("Restablecimiento con token inexistente: falla con error genérico")
    void restablecimientoConTokenInexistenteFalla() {
        when(passwordResetRepository.findByTokenHashConUsuario(anyString())).thenReturn(Optional.empty());

        ExcepcionApi excepcion = assertThrows(ExcepcionApi.class,
                () -> authService.restablecerContrasena("no-existe", "NuevaClave2026!", "127.0.0.1", "JUnit"));

        assertEquals(HttpStatus.BAD_REQUEST, excepcion.getStatus());
        verify(userRepository, never()).save(any(Usuario.class));
    }

    @Test
    @DisplayName("Restablecimiento con contraseña débil: falla y no consume el token")
    void restablecimientoConContrasenaDebilFalla() {
        String token = "token-con-clave-debil";
        RecuperacionContrasena registro = registroToken(token, LocalDateTime.now().plusMinutes(10));
        when(passwordResetRepository.findByTokenHashConUsuario(hashSha256(token))).thenReturn(Optional.of(registro));

        ExcepcionApi excepcion = assertThrows(ExcepcionApi.class,
                () -> authService.restablecerContrasena(token, "debil", "127.0.0.1", "JUnit"));

        assertEquals(HttpStatus.BAD_REQUEST, excepcion.getStatus());
        assertTrue(excepcion.getMessage().contains("contraseña"));
        verify(passwordResetRepository, never()).marcarUsadoSiVigente(anyString(), any());
        verify(passwordEncoder, never()).encode(anyString());
        verify(userRepository, never()).save(any(Usuario.class));
    }

    @Test
    @DisplayName("Restablecimiento concurrente: si el token ya fue consumido atómicamente, falla")
    void restablecimientoConConsumoConcurrenteFalla() {
        String token = "token-carrera";
        RecuperacionContrasena registro = registroToken(token, LocalDateTime.now().plusMinutes(10));
        when(passwordResetRepository.findByTokenHashConUsuario(hashSha256(token))).thenReturn(Optional.of(registro));
        when(passwordResetRepository.marcarUsadoSiVigente(eq(hashSha256(token)), any(LocalDateTime.class))).thenReturn(0);

        ExcepcionApi excepcion = assertThrows(ExcepcionApi.class,
                () -> authService.restablecerContrasena(token, "NuevaClave2026!", "127.0.0.1", "JUnit"));

        assertEquals(HttpStatus.BAD_REQUEST, excepcion.getStatus());
        verify(userRepository, never()).save(any(Usuario.class));
    }

    @Test
    @DisplayName("Login con MFA activo: devuelve desafío efímero sin access, refresh ni usuario")
    void loginConMfaActivoDevuelveDesafioSinTokens() {
        UsuarioMfa mfa = new UsuarioMfa();
        mfa.setUsuarioId(1L);
        mfa.setEnabled(true);
        mfa.setSecretBase32("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ");

        when(userRepository.findByUsername("admin.rectoria")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches(PASSWORD, HASH)).thenReturn(true);
        when(mfaRepository.findById(1L)).thenReturn(Optional.of(mfa));
        when(jwtTokenProvider.generateMfaToken("admin.rectoria", 0)).thenReturn("mfa-token-efimero");

        DtoRespuestaLogin respuesta = authService.login(
                solicitud("admin.rectoria", PASSWORD), "127.0.0.1", "JUnit");

        assertTrue(respuesta.getMfaRequired());
        assertEquals("mfa-token-efimero", respuesta.getMfaToken());
        assertNull(respuesta.getToken());
        assertNull(respuesta.getRefreshToken());
        assertNull(respuesta.getTokenType());
        assertNull(respuesta.getUser());
        assertEquals(0, usuario.getFailedAttempts());
        verify(jwtTokenProvider, never()).generateToken(anyString(), anyInt());
        verify(jwtTokenProvider, never()).generateRefreshToken(anyString(), anyInt());
        verify(userMapper, never()).toDto(any(Usuario.class));
    }

    @Test
    @DisplayName("Refresh con una versión de token anterior: rechaza y no emite tokens nuevos")
    void refreshConVersionAntiguaFalla() {
        usuario.setTokenVersion(3);
        when(jwtTokenProvider.validateToken("refresh-viejo")).thenReturn(true);
        when(jwtTokenProvider.extractTipoToken("refresh-viejo")).thenReturn(ProveedorTokenJwt.TIPO_REFRESCO);
        when(jwtTokenProvider.extractUsername("refresh-viejo")).thenReturn("admin.rectoria");
        when(jwtTokenProvider.extractJti("refresh-viejo")).thenReturn("jti-viejo");
        when(jwtTokenProvider.extractVersion("refresh-viejo")).thenReturn(2);
        when(revokedTokens.estaRevocado("jti-viejo")).thenReturn(false);
        when(userRepository.findByUsernameWithRolesAndPermissions("admin.rectoria"))
                .thenReturn(Optional.of(usuario));

        ExcepcionApi excepcion = assertThrows(ExcepcionApi.class,
                () -> authService.refresh("refresh-viejo", "127.0.0.1", "JUnit"));

        assertEquals(HttpStatus.UNAUTHORIZED, excepcion.getStatus());
        verify(jwtTokenProvider, never()).generateToken(anyString(), anyInt());
        verify(jwtTokenProvider, never()).generateRefreshToken(anyString(), anyInt());
        verify(revokedTokens, never()).revocar(anyString(), any());
    }

    @Test
    @DisplayName("emitirSesion emite tokens con la versión vigente y actualiza la última conexión")
    void emitirSesionActualizaPresencia() {
        when(userRepository.findByUsernameWithRolesAndPermissions("admin.rectoria"))
                .thenReturn(Optional.of(usuario));
        when(jwtTokenProvider.generateToken("admin.rectoria", 0)).thenReturn("acceso-mfa");
        when(jwtTokenProvider.generateRefreshToken("admin.rectoria", 0)).thenReturn("refresco-mfa");
        when(jwtTokenProvider.getJwtExpirationMs()).thenReturn(3_600_000L);
        when(jwtTokenProvider.getRefreshExpirationMs()).thenReturn(604_800_000L);
        when(userMapper.toDto(usuario)).thenReturn(new DtoRespuestaUsuario());

        DtoRespuestaLogin respuesta = authService.emitirSesion("admin.rectoria", "127.0.0.1", "JUnit");

        assertEquals("acceso-mfa", respuesta.getToken());
        assertEquals("refresco-mfa", respuesta.getRefreshToken());
        assertNotNull(usuario.getLastSeen());
        verify(userRepository).save(usuario);
    }

    private RecuperacionContrasena registroToken(String token, LocalDateTime expiraAt) {
        RecuperacionContrasena registro = new RecuperacionContrasena();
        registro.setUsuario(usuario);
        registro.setTokenHash(hashSha256(token));
        registro.setExpiraAt(expiraAt);
        registro.setCreatedAt(LocalDateTime.now());
        registro.setCreatedBy(usuario.getUsername());
        return registro;
    }

    private String hashSha256(String valor) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(valor.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    @Test
    @DisplayName("Usuario inexistente: devuelve 401 y registra el intento en auditoría")
    void usuarioInexistenteDevuelveNoAutorizado() {
        when(userRepository.findByUsername("desconocido")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("desconocido")).thenReturn(Optional.empty());

        ExcepcionApi excepcion = assertThrows(ExcepcionApi.class,
                () -> authService.login(solicitud("desconocido", PASSWORD), "127.0.0.1", "JUnit"));

        assertEquals(HttpStatus.UNAUTHORIZED, excepcion.getStatus());
        verify(auditService).log(anyString(), any(), anyString(), anyString(), anyString(),
                anyString(), anyString(), anyString(), any(), any(), any());
        assertFalse(usuario.isAccountLocked());
    }

    @Test
    @DisplayName("Refresh válido: rota el token, revoca el jti usado y emite un nuevo par de tokens")
    void refreshValidoRotaYRevocaTokenAnterior() {
        Date expiracion = new Date(System.currentTimeMillis() + 600_000L);
        when(jwtTokenProvider.validateToken("refresh-antiguo")).thenReturn(true);
        when(jwtTokenProvider.extractTipoToken("refresh-antiguo")).thenReturn(ProveedorTokenJwt.TIPO_REFRESCO);
        when(jwtTokenProvider.extractUsername("refresh-antiguo")).thenReturn("admin.rectoria");
        when(jwtTokenProvider.extractJti("refresh-antiguo")).thenReturn("jti-antiguo");
        when(jwtTokenProvider.extractExpiration("refresh-antiguo")).thenReturn(expiracion);
        when(jwtTokenProvider.extractVersion("refresh-antiguo")).thenReturn(0);
        when(revokedTokens.estaRevocado("jti-antiguo")).thenReturn(false);
        when(userRepository.findByUsernameWithRolesAndPermissions("admin.rectoria")).thenReturn(Optional.of(usuario));
        when(jwtTokenProvider.generateToken("admin.rectoria", 0)).thenReturn("jwt-de-acceso-nuevo");
        when(jwtTokenProvider.generateRefreshToken("admin.rectoria", 0)).thenReturn("refresh-nuevo");
        when(jwtTokenProvider.getJwtExpirationMs()).thenReturn(3_600_000L);
        when(jwtTokenProvider.getRefreshExpirationMs()).thenReturn(604_800_000L);
        when(userMapper.toDto(usuario)).thenReturn(new DtoRespuestaUsuario());

        DtoRespuestaLogin respuesta = authService.refresh("refresh-antiguo", "127.0.0.1", "JUnit");

        assertEquals("jwt-de-acceso-nuevo", respuesta.getToken());
        assertEquals("refresh-nuevo", respuesta.getRefreshToken());
        verify(revokedTokens).revocar("jti-antiguo", expiracion.toInstant());
        verify(userRepository, never()).save(any(Usuario.class));
    }

    @Test
    @DisplayName("Refresh con token revocado: devuelve 401 y no emite tokens nuevos")
    void refreshConTokenRevocadoDevuelveNoAutorizado() {
        when(jwtTokenProvider.validateToken("refresh-revocado")).thenReturn(true);
        when(jwtTokenProvider.extractTipoToken("refresh-revocado")).thenReturn(ProveedorTokenJwt.TIPO_REFRESCO);
        when(jwtTokenProvider.extractUsername("refresh-revocado")).thenReturn("admin.rectoria");
        when(jwtTokenProvider.extractJti("refresh-revocado")).thenReturn("jti-revocado");
        when(revokedTokens.estaRevocado("jti-revocado")).thenReturn(true);

        ExcepcionApi excepcion = assertThrows(ExcepcionApi.class,
                () -> authService.refresh("refresh-revocado", "127.0.0.1", "JUnit"));

        assertEquals(HttpStatus.UNAUTHORIZED, excepcion.getStatus());
        verify(jwtTokenProvider, never()).generateToken(anyString(), anyInt());
        verify(jwtTokenProvider, never()).generateRefreshToken(anyString(), anyInt());
    }

    @Test
    @DisplayName("Refresh con un token de acceso: se rechaza porque el tipo no es refresh")
    void refreshConTokenDeAccesoEsRechazado() {
        when(jwtTokenProvider.validateToken("jwt-de-acceso")).thenReturn(true);
        when(jwtTokenProvider.extractTipoToken("jwt-de-acceso")).thenReturn(ProveedorTokenJwt.TIPO_ACCESO);

        ExcepcionApi excepcion = assertThrows(ExcepcionApi.class,
                () -> authService.refresh("jwt-de-acceso", "127.0.0.1", "JUnit"));

        assertEquals(HttpStatus.UNAUTHORIZED, excepcion.getStatus());
        verify(revokedTokens, never()).estaRevocado(anyString());
    }
}
