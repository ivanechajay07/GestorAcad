package com.gestoracad.service;

import com.gestoracad.dto.DtoConfiguracionMfa;
import com.gestoracad.dto.DtoEstadoMfa;
import com.gestoracad.dto.DtoRespuestaLogin;
import com.gestoracad.entity.Usuario;
import com.gestoracad.entity.UsuarioMfa;
import com.gestoracad.entity.UsuarioMfaRecovery;
import com.gestoracad.exception.ExcepcionApi;
import com.gestoracad.repository.RepositorioUsuario;
import com.gestoracad.repository.RepositorioUsuarioMfa;
import com.gestoracad.repository.RepositorioUsuarioMfaRecovery;
import com.gestoracad.security.ProveedorTokenJwt;
import com.gestoracad.security.Totp;
import com.gestoracad.service.impl.ServicioMfaImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias del servicio MFA (TOTP + códigos de recuperación).
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@ExtendWith(MockitoExtension.class)
class ServicioMfaTest {

    private static final String USERNAME = "admin.rectoria";
    private static final Long USER_ID = 1L;
    private static final String PASSWORD_HASH = "$2a$10$hashbcryptdeprueba";
    private static final String SECRETO = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";

    @Mock
    private RepositorioUsuario userRepository;

    @Mock
    private RepositorioUsuarioMfa mfaRepository;

    @Mock
    private RepositorioUsuarioMfaRecovery recoveryRepository;

    @Mock
    private ProveedorTokenJwt jwtTokenProvider;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private ServicioAuditoria auditService;

    @Mock
    private ServicioAutenticacion authService;

    @InjectMocks
    private ServicioMfaImpl mfaService;

    private Usuario usuario;

    @BeforeEach
    void setUp() {
        usuario = new Usuario();
        usuario.setId(USER_ID);
        usuario.setUsername(USERNAME);
        usuario.setEmail("admin@gestoracad.edu");
        usuario.setPasswordHash(PASSWORD_HASH);
        usuario.setActive(true);
    }

    private UsuarioMfa mfa(boolean enabled) {
        UsuarioMfa mfa = new UsuarioMfa();
        mfa.setUsuarioId(USER_ID);
        mfa.setSecretBase32(SECRETO);
        mfa.setEnabled(enabled);
        return mfa;
    }

    @Test
    @DisplayName("status devuelve false cuando la cuenta no tiene configuración MFA")
    void statusSinConfiguracion() {
        when(userRepository.findByUsername(USERNAME)).thenReturn(Optional.of(usuario));
        when(mfaRepository.findById(USER_ID)).thenReturn(Optional.empty());

        DtoEstadoMfa estado = mfaService.status(USERNAME);

        assertFalse(estado.isEnabled());
    }

    @Test
    @DisplayName("setup genera secreto de 20 bytes, URI otpauth y 8 códigos de recuperación hasheados")
    void setupGeneraSecretoYCodigos() {
        when(userRepository.findByUsername(USERNAME)).thenReturn(Optional.of(usuario));
        when(mfaRepository.findById(USER_ID)).thenReturn(Optional.empty());

        DtoConfiguracionMfa configuracion = mfaService.setup(USERNAME);

        assertNotNull(configuracion.getSecret());
        assertEquals(Totp.SECRET_BYTES, Totp.decodificarBase32(configuracion.getSecret()).length);
        assertTrue(configuracion.getOtpauthUri().startsWith("otpauth://totp/"));
        assertEquals(8, configuracion.getRecoveryCodes().size());
        assertTrue(configuracion.getRecoveryCodes().stream().allMatch(c -> c.length() == 10));

        ArgumentCaptor<UsuarioMfa> mfaCaptor = ArgumentCaptor.forClass(UsuarioMfa.class);
        verify(mfaRepository).save(mfaCaptor.capture());
        assertFalse(mfaCaptor.getValue().isEnabled(), "El MFA debe quedar pendiente hasta confirmar");
        assertEquals(configuracion.getSecret(), mfaCaptor.getValue().getSecretBase32());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<UsuarioMfaRecovery> recoveryCaptor = ArgumentCaptor.forClass(UsuarioMfaRecovery.class);
        verify(recoveryRepository, times(8)).save(recoveryCaptor.capture());
        List<UsuarioMfaRecovery> guardados = recoveryCaptor.getAllValues();
        assertEquals(8, guardados.size());
        assertTrue(guardados.stream().allMatch(r -> r.getCodeHash().length() == 64));
        List<String> hashesEsperados = configuracion.getRecoveryCodes().stream()
                .map(this::hashSha256).toList();
        assertTrue(guardados.stream().allMatch(r -> hashesEsperados.contains(r.getCodeHash())));
        verify(recoveryRepository).eliminarPorUsuario(USER_ID);
    }

    @Test
    @DisplayName("setup rechaza la operación cuando MFA ya está activo")
    void setupRechazaSiYaEstaActivo() {
        when(userRepository.findByUsername(USERNAME)).thenReturn(Optional.of(usuario));
        when(mfaRepository.findById(USER_ID)).thenReturn(Optional.of(mfa(true)));

        ExcepcionApi excepcion = assertThrows(ExcepcionApi.class, () -> mfaService.setup(USERNAME));

        assertEquals(HttpStatus.CONFLICT, excepcion.getStatus());
        verify(mfaRepository, never()).save(any(UsuarioMfa.class));
        verify(recoveryRepository, never()).eliminarPorUsuario(any());
    }

    @Test
    @DisplayName("confirm con TOTP válido activa MFA y conserva la versión de tokens")
    void confirmActivaMfaSinRevocarSesion() {
        UsuarioMfa mfa = mfa(false);
        when(userRepository.findByUsername(USERNAME)).thenReturn(Optional.of(usuario));
        when(mfaRepository.findById(USER_ID)).thenReturn(Optional.of(mfa));

        DtoEstadoMfa estado = mfaService.confirm(USERNAME, Totp.codigoActual(SECRETO));

        assertTrue(estado.isEnabled());
        assertTrue(mfa.isEnabled());
        assertNotNull(mfa.getConfirmedAt());
        assertEquals(0, usuario.getTokenVersion(),
                "Activar MFA no debe invalidar la sesión actual");
        verify(mfaRepository).save(mfa);
        verify(userRepository, never()).save(any(Usuario.class));
    }

    @Test
    @DisplayName("confirm con código inválido no activa MFA ni incrementa la versión")
    void confirmRechazaCodigoInvalido() {
        UsuarioMfa mfa = mfa(false);
        when(userRepository.findByUsername(USERNAME)).thenReturn(Optional.of(usuario));
        when(mfaRepository.findById(USER_ID)).thenReturn(Optional.of(mfa));

        ExcepcionApi excepcion = assertThrows(ExcepcionApi.class,
                () -> mfaService.confirm(USERNAME, "12345"));

        assertEquals(HttpStatus.BAD_REQUEST, excepcion.getStatus());
        assertFalse(mfa.isEnabled());
        assertEquals(0, usuario.getTokenVersion());
        verify(mfaRepository, never()).save(any(UsuarioMfa.class));
    }

    @Test
    @DisplayName("disable exige contraseña y TOTP válidos, borra el secreto y conserva la sesión")
    void disableEliminaSecretoSinRevocarSesion() {
        UsuarioMfa mfa = mfa(true);
        when(userRepository.findByUsername(USERNAME)).thenReturn(Optional.of(usuario));
        when(mfaRepository.findById(USER_ID)).thenReturn(Optional.of(mfa));
        when(passwordEncoder.matches("ClaveSegura2026!", PASSWORD_HASH)).thenReturn(true);

        DtoEstadoMfa estado = mfaService.disable(
                USERNAME, "ClaveSegura2026!", Totp.codigoActual(SECRETO));

        assertFalse(estado.isEnabled());
        assertEquals(0, usuario.getTokenVersion(),
                "Desactivar MFA no debe invalidar la sesión actual");
        verify(recoveryRepository).eliminarPorUsuario(USER_ID);
        verify(mfaRepository).delete(mfa);
        verify(userRepository, never()).save(any(Usuario.class));
    }

    @Test
    @DisplayName("disable con contraseña incorrecta devuelve 401 y conserva MFA")
    void disableRechazaPasswordIncorrecta() {
        UsuarioMfa mfa = mfa(true);
        when(userRepository.findByUsername(USERNAME)).thenReturn(Optional.of(usuario));
        when(mfaRepository.findById(USER_ID)).thenReturn(Optional.of(mfa));
        when(passwordEncoder.matches("incorrecta", PASSWORD_HASH)).thenReturn(false);

        ExcepcionApi excepcion = assertThrows(ExcepcionApi.class,
                () -> mfaService.disable(USERNAME, "incorrecta", Totp.codigoActual(SECRETO)));

        assertEquals(HttpStatus.UNAUTHORIZED, excepcion.getStatus());
        verify(mfaRepository, never()).delete(any(UsuarioMfa.class));
        verify(recoveryRepository, never()).eliminarPorUsuario(any());
        assertEquals(0, usuario.getTokenVersion());
    }

    @Test
    @DisplayName("verifyLogin con TOTP válido emite la sesión completa")
    void verifyLoginConTotpValidoEmiteSesion() {
        DtoRespuestaLogin esperada = new DtoRespuestaLogin();
        esperada.setToken("access-mfa");
        prepararTokenMfa(0);
        when(userRepository.findByUsernameWithRolesAndPermissions(USERNAME)).thenReturn(Optional.of(usuario));
        when(mfaRepository.findById(USER_ID)).thenReturn(Optional.of(mfa(true)));
        when(authService.emitirSesion(USERNAME, "127.0.0.1", "JUnit")).thenReturn(esperada);

        DtoRespuestaLogin respuesta = mfaService.verifyLogin(
                "mfa-token", Totp.codigoActual(SECRETO), "127.0.0.1", "JUnit");

        assertSame(esperada, respuesta);
        verify(authService).emitirSesion(USERNAME, "127.0.0.1", "JUnit");
    }

    @Test
    @DisplayName("Cinco códigos incorrectos bloquean la verificación MFA durante 5 minutos")
    void cincoFallosBloqueanMfa() {
        prepararTokenMfa(0);
        when(userRepository.findByUsernameWithRolesAndPermissions(USERNAME)).thenReturn(Optional.of(usuario));
        UsuarioMfa mfa = mfa(true);
        when(mfaRepository.findById(USER_ID)).thenReturn(Optional.of(mfa));

        for (int intento = 1; intento <= 5; intento++) {
            int actual = intento;
            ExcepcionApi excepcion = assertThrows(ExcepcionApi.class,
                    () -> mfaService.verifyLogin("mfa-token", "12345", "127.0.0.1", "JUnit"));
            assertEquals(actual < 5 ? HttpStatus.UNAUTHORIZED : HttpStatus.LOCKED, excepcion.getStatus());
        }

        assertEquals(5, mfa.getFailedAttempts());
        assertNotNull(mfa.getLockedUntil());
        assertTrue(mfa.getLockedUntil().isAfter(LocalDateTime.now()));

        ExcepcionApi bloqueada = assertThrows(ExcepcionApi.class,
                () -> mfaService.verifyLogin("mfa-token", Totp.codigoActual(SECRETO), "127.0.0.1", "JUnit"));
        assertEquals(HttpStatus.LOCKED, bloqueada.getStatus());
        assertTrue(bloqueada.getMessage().contains("minuto"));
        verify(authService, never()).emitirSesion(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Un código de recuperación funciona una sola vez y no se reutiliza")
    void codigoRecuperacionUnSoloUso() {
        prepararTokenMfa(0);
        when(userRepository.findByUsernameWithRolesAndPermissions(USERNAME)).thenReturn(Optional.of(usuario));
        when(mfaRepository.findById(USER_ID)).thenReturn(Optional.of(mfa(true)));
        when(authService.emitirSesion(USERNAME, "127.0.0.1", "JUnit")).thenReturn(new DtoRespuestaLogin());

        String codigo = "ABCDEFGHIJ";
        UsuarioMfaRecovery registro = new UsuarioMfaRecovery();
        registro.setId(99L);
        registro.setUsuarioId(USER_ID);
        registro.setCodeHash(hashSha256(codigo));

        AtomicBoolean usado = new AtomicBoolean(false);
        when(recoveryRepository.findByUsuarioIdAndCodeHashAndUsedAtIsNull(USER_ID, hashSha256(codigo)))
                .thenAnswer(invocation -> usado.get() ? Optional.empty() : Optional.of(registro));
        when(recoveryRepository.marcarUsadoSiNoUsado(eq(99L), any(LocalDateTime.class)))
                .thenAnswer(invocation -> usado.getAndSet(true) ? 0 : 1);

        assertNotNull(mfaService.verifyLogin("mfa-token", codigo, "127.0.0.1", "JUnit"));
        assertTrue(usado.get());

        ExcepcionApi excepcion = assertThrows(ExcepcionApi.class,
                () -> mfaService.verifyLogin("mfa-token", codigo, "127.0.0.1", "JUnit"));
        assertEquals(HttpStatus.UNAUTHORIZED, excepcion.getStatus());
        verify(recoveryRepository, times(1)).marcarUsadoSiNoUsado(eq(99L), any(LocalDateTime.class));
    }

    @Test
    @DisplayName("verifyLogin rechaza un token con versión distinta a la vigente")
    void verifyLoginRechazaVersionAntigua() {
        prepararTokenMfa(2);
        usuario.setTokenVersion(3);
        when(userRepository.findByUsernameWithRolesAndPermissions(USERNAME)).thenReturn(Optional.of(usuario));

        ExcepcionApi excepcion = assertThrows(ExcepcionApi.class,
                () -> mfaService.verifyLogin("mfa-token", "123456", "127.0.0.1", "JUnit"));

        assertEquals(HttpStatus.UNAUTHORIZED, excepcion.getStatus());
        verify(mfaRepository, never()).findById(any());
        verify(authService, never()).emitirSesion(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("verifyLogin rechaza un token que no sea de tipo mfa")
    void verifyLoginRechazaTipoIncorrecto() {
        when(jwtTokenProvider.validateToken("access-token")).thenReturn(true);
        when(jwtTokenProvider.extractTipoToken("access-token")).thenReturn(ProveedorTokenJwt.TIPO_ACCESO);

        ExcepcionApi excepcion = assertThrows(ExcepcionApi.class,
                () -> mfaService.verifyLogin("access-token", "123456", "127.0.0.1", "JUnit"));

        assertEquals(HttpStatus.UNAUTHORIZED, excepcion.getStatus());
        verify(userRepository, never()).findByUsernameWithRolesAndPermissions(anyString());
    }

    private void prepararTokenMfa(int version) {
        when(jwtTokenProvider.validateToken("mfa-token")).thenReturn(true);
        when(jwtTokenProvider.extractTipoToken("mfa-token")).thenReturn(ProveedorTokenJwt.TIPO_MFA);
        when(jwtTokenProvider.extractUsername("mfa-token")).thenReturn(USERNAME);
        when(jwtTokenProvider.extractVersion("mfa-token")).thenReturn(version);
    }

    private String hashSha256(String valor) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(valor.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
