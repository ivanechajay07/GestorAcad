package com.gestoracad.service.impl;

import com.gestoracad.audit.AccionAuditoria;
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
import com.gestoracad.service.ServicioAuditoria;
import com.gestoracad.service.ServicioAutenticacion;
import com.gestoracad.service.ServicioMfa;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Implementación del servicio MFA basado en TOTP.
 * El secreto se guarda en Base32 y solo queda activo tras confirmar un código.
 * Los códigos de recuperación se persisten como hashes SHA-256 y se consumen
 * una única vez. Los intentos fallidos de verificación bloquean la cuenta MFA
 * durante 5 minutos tras 5 fallos. Activar o desactivar MFA no incrementa
 * {@code token_version} para no invalidar la sesión que realiza el cambio.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Service
public class ServicioMfaImpl implements ServicioMfa {

    private static final Logger log = LoggerFactory.getLogger(ServicioMfaImpl.class);

    private static final int MAX_INTENTOS_FALLIDOS = 5;
    private static final Duration BLOQUEO_MFA = Duration.ofMinutes(5);
    private static final int CODIGOS_RECUPERACION = 8;
    private static final int LONGITUD_CODIGO_RECUPERACION = 10;
    private static final String ALFABETO_RECUPERACION = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final RepositorioUsuario userRepository;
    private final RepositorioUsuarioMfa mfaRepository;
    private final RepositorioUsuarioMfaRecovery recoveryRepository;
    private final ProveedorTokenJwt jwtTokenProvider;
    private final PasswordEncoder passwordEncoder;
    private final ServicioAuditoria auditService;
    private final ServicioAutenticacion authService;

    @Value("${application.security.mfa.issuer:GestorAcad}")
    private String issuer = "GestorAcad";

    public ServicioMfaImpl(RepositorioUsuario userRepository,
                           RepositorioUsuarioMfa mfaRepository,
                           RepositorioUsuarioMfaRecovery recoveryRepository,
                           ProveedorTokenJwt jwtTokenProvider,
                           PasswordEncoder passwordEncoder,
                           ServicioAuditoria auditService,
                           ServicioAutenticacion authService) {
        this.userRepository = userRepository;
        this.mfaRepository = mfaRepository;
        this.recoveryRepository = recoveryRepository;
        this.jwtTokenProvider = jwtTokenProvider;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.authService = authService;
    }

    @Override
    @Transactional(readOnly = true)
    public DtoEstadoMfa status(String username) {
        Usuario usuario = buscarUsuario(username);
        boolean habilitado = mfaRepository.findById(usuario.getId())
                .map(UsuarioMfa::isEnabled)
                .orElse(false);
        return new DtoEstadoMfa(habilitado);
    }

    @Override
    @Transactional
    public DtoConfiguracionMfa setup(String username) {
        Usuario usuario = buscarUsuario(username);
        UsuarioMfa mfa = mfaRepository.findById(usuario.getId()).orElse(null);

        if (mfa != null && mfa.isEnabled()) {
            auditService.log(username, AccionAuditoria.UPDATE, "SEGURIDAD",
                    "Setup MFA rechazado: el MFA ya está activo",
                    "/api/v1/auth/mfa/setup", "POST", null, "FAILURE", null,
                    "tb_usuario_mfa", usuario.getId());
            throw new ExcepcionApi("MFA ya está activo para esta cuenta", HttpStatus.CONFLICT);
        }

        if (mfa == null) {
            mfa = new UsuarioMfa();
            mfa.setUsuarioId(usuario.getId());
        }
        String secreto = Totp.generarSecreto();
        mfa.setSecretBase32(secreto);
        mfa.setEnabled(false);
        mfa.setFailedAttempts(0);
        mfa.setLockedUntil(null);
        mfa.setConfirmedAt(null);
        mfaRepository.save(mfa);

        // Regenerar el setup invalida los códigos de recuperación anteriores.
        recoveryRepository.eliminarPorUsuario(usuario.getId());

        List<String> codigos = generarCodigosRecuperacion();
        LocalDateTime ahora = LocalDateTime.now();
        for (String codigo : codigos) {
            UsuarioMfaRecovery registro = new UsuarioMfaRecovery();
            registro.setUsuarioId(usuario.getId());
            registro.setCodeHash(hashSha256(codigo));
            registro.setCreatedAt(ahora);
            recoveryRepository.save(registro);
        }

        auditService.log(username, AccionAuditoria.UPDATE, "SEGURIDAD",
                "Configuración MFA iniciada; secreto pendiente de confirmación",
                "/api/v1/auth/mfa/setup", "POST", null, "SUCCESS", null,
                "tb_usuario_mfa", usuario.getId());

        return new DtoConfiguracionMfa(secreto,
                Totp.otpauthUri(issuer, usuario.getEmail(), secreto), codigos);
    }

    @Override
    @Transactional
    public DtoEstadoMfa confirm(String username, String code) {
        Usuario usuario = buscarUsuario(username);
        UsuarioMfa mfa = mfaRepository.findById(usuario.getId())
                .orElseThrow(() -> new ExcepcionApi("No hay una configuración MFA pendiente", HttpStatus.BAD_REQUEST));

        if (mfa.isEnabled()) {
            throw new ExcepcionApi("MFA ya está activo para esta cuenta", HttpStatus.CONFLICT);
        }
        if (mfa.getSecretBase32() == null || !Totp.verificar(mfa.getSecretBase32(), code)) {
            auditService.log(username, AccionAuditoria.UPDATE, "SEGURIDAD",
                    "Confirmación MFA rechazada: código TOTP inválido",
                    "/api/v1/auth/mfa/confirm", "POST", null, "FAILURE", null,
                    "tb_usuario_mfa", usuario.getId());
            throw new ExcepcionApi("Código de verificación inválido", HttpStatus.BAD_REQUEST);
        }

        mfa.setEnabled(true);
        mfa.setConfirmedAt(LocalDateTime.now());
        mfa.setFailedAttempts(0);
        mfa.setLockedUntil(null);
        mfaRepository.save(mfa);

        // Se conserva la sesión actual: activar MFA ya exige una sesión
        // autenticada y no debe expulsar al usuario que acaba de configurarlo.
        auditService.log(username, AccionAuditoria.UPDATE, "SEGURIDAD",
                "MFA activado para la cuenta",
                "/api/v1/auth/mfa/confirm", "POST", null, "SUCCESS", null,
                "tb_usuario_mfa", usuario.getId());
        return new DtoEstadoMfa(true);
    }

    @Override
    @Transactional(noRollbackFor = ExcepcionApi.class)
    public DtoEstadoMfa disable(String username, String password, String code) {
        Usuario usuario = buscarUsuario(username);
        UsuarioMfa mfa = mfaRepository.findById(usuario.getId())
                .orElseThrow(() -> new ExcepcionApi("MFA no está activo para esta cuenta", HttpStatus.CONFLICT));

        if (!mfa.isEnabled()) {
            throw new ExcepcionApi("MFA no está activo para esta cuenta", HttpStatus.CONFLICT);
        }
        if (password == null || !passwordEncoder.matches(password, usuario.getPasswordHash())) {
            auditService.log(username, AccionAuditoria.UPDATE, "SEGURIDAD",
                    "Desactivación MFA rechazada: contraseña incorrecta",
                    "/api/v1/auth/mfa/disable", "POST", null, "FAILURE", null,
                    "tb_usuario_mfa", usuario.getId());
            throw new ExcepcionApi("La contraseña es incorrecta", HttpStatus.UNAUTHORIZED);
        }
        if (!codigoValido(usuario.getId(), mfa.getSecretBase32(), code)) {
            auditService.log(username, AccionAuditoria.UPDATE, "SEGURIDAD",
                    "Desactivación MFA rechazada: código TOTP o de recuperación inválido",
                    "/api/v1/auth/mfa/disable", "POST", null, "FAILURE", null,
                    "tb_usuario_mfa", usuario.getId());
            throw new ExcepcionApi("Código de verificación inválido", HttpStatus.BAD_REQUEST);
        }

        recoveryRepository.eliminarPorUsuario(usuario.getId());
        mfaRepository.delete(mfa);

        // Se conserva la sesión actual: desactivar exige contraseña + código y
        // el usuario ya está autenticado; no debe quedar sin sesión tras el cambio.
        auditService.log(username, AccionAuditoria.UPDATE, "SEGURIDAD",
                "MFA desactivado; secreto y códigos eliminados",
                "/api/v1/auth/mfa/disable", "POST", null, "SUCCESS", null,
                "tb_usuario_mfa", usuario.getId());
        return new DtoEstadoMfa(false);
    }

    @Override
    @Transactional(noRollbackFor = ExcepcionApi.class)
    public DtoRespuestaLogin verifyLogin(String mfaToken, String code, String clientIp, String userAgent) {
        if (mfaToken == null || mfaToken.isBlank()
                || !jwtTokenProvider.validateToken(mfaToken)
                || !ProveedorTokenJwt.TIPO_MFA.equals(jwtTokenProvider.extractTipoToken(mfaToken))) {
            auditService.log("SISTEMA", AccionAuditoria.LOGIN, "SEGURIDAD",
                    "Verificación MFA rechazada: token MFA inválido o de tipo incorrecto",
                    "/api/v1/auth/mfa/verify", "POST", clientIp, "FAILURE", userAgent,
                    "tb_usuario_mfa", null);
            throw new ExcepcionApi("Token MFA inválido o expirado", HttpStatus.UNAUTHORIZED);
        }

        String username = jwtTokenProvider.extractUsername(mfaToken);
        Integer versionToken = jwtTokenProvider.extractVersion(mfaToken);

        Usuario usuario = userRepository.findByUsernameWithRolesAndPermissions(username)
                .orElseThrow(() -> new ExcepcionApi("Token MFA inválido", HttpStatus.UNAUTHORIZED));

        if (!usuario.isActive()) {
            throw new ExcepcionApi("La cuenta está deshabilitada. Contacte al administrador.", HttpStatus.FORBIDDEN);
        }
        if (versionToken == null || versionToken != usuario.getTokenVersion()) {
            auditService.log(username, AccionAuditoria.LOGIN, "SEGURIDAD",
                    "Verificación MFA rechazada: token de una versión revocada",
                    "/api/v1/auth/mfa/verify", "POST", clientIp, "FAILURE", userAgent,
                    "tb_usuarios", usuario.getId());
            throw new ExcepcionApi("Token MFA revocado: inicia sesión nuevamente", HttpStatus.UNAUTHORIZED);
        }

        UsuarioMfa mfa = mfaRepository.findById(usuario.getId())
                .filter(UsuarioMfa::isEnabled)
                .orElseThrow(() -> new ExcepcionApi("MFA no está activo para esta cuenta", HttpStatus.UNAUTHORIZED));

        validarBloqueo(mfa, username, clientIp, userAgent);

        boolean valido = Totp.verificar(mfa.getSecretBase32(), code)
                || consumirCodigoRecuperacion(usuario.getId(), code);

        if (!valido) {
            int intentos = mfa.getFailedAttempts() + 1;
            mfa.setFailedAttempts(intentos);

            if (intentos >= MAX_INTENTOS_FALLIDOS) {
                mfa.setLockedUntil(LocalDateTime.now().plus(BLOQUEO_MFA));
                mfaRepository.save(mfa);
                auditService.log(username, AccionAuditoria.LOGIN, "SEGURIDAD",
                        "Verificación MFA bloqueada temporalmente tras " + intentos + " intentos fallidos",
                        "/api/v1/auth/mfa/verify", "POST", clientIp, "FAILURE", userAgent,
                        "tb_usuario_mfa", usuario.getId());
                throw new ExcepcionApi(
                        "Demasiados intentos MFA fallidos. Intenta nuevamente en 5 minutos.",
                        HttpStatus.LOCKED);
            }

            mfaRepository.save(mfa);
            auditService.log(username, AccionAuditoria.LOGIN, "SEGURIDAD",
                    "Código MFA incorrecto (" + intentos + "/" + MAX_INTENTOS_FALLIDOS + ")",
                    "/api/v1/auth/mfa/verify", "POST", clientIp, "FAILURE", userAgent,
                    "tb_usuario_mfa", usuario.getId());
            throw new ExcepcionApi(
                    "Código MFA incorrecto. Intento " + intentos + " de " + MAX_INTENTOS_FALLIDOS + ".",
                    HttpStatus.UNAUTHORIZED);
        }

        mfa.setFailedAttempts(0);
        mfa.setLockedUntil(null);
        mfaRepository.save(mfa);

        DtoRespuestaLogin respuesta = authService.emitirSesion(username, clientIp, userAgent);

        auditService.log(username, AccionAuditoria.LOGIN, "SEGURIDAD",
                "Inicio de sesión exitoso con verificación MFA: " + username,
                "/api/v1/auth/mfa/verify", "POST", clientIp, "SUCCESS", userAgent,
                "tb_usuarios", usuario.getId());
        return respuesta;
    }

    private void validarBloqueo(UsuarioMfa mfa, String username, String clientIp, String userAgent) {
        LocalDateTime ahora = LocalDateTime.now();
        if (mfa.getLockedUntil() == null) {
            return;
        }
        if (!mfa.getLockedUntil().isAfter(ahora)) {
            mfa.setLockedUntil(null);
            mfa.setFailedAttempts(0);
            mfaRepository.save(mfa);
            return;
        }

        long segundos = Duration.between(ahora, mfa.getLockedUntil()).getSeconds();
        long minutos = Math.max(1, (segundos + 59) / 60);
        auditService.log(username, AccionAuditoria.LOGIN, "SEGURIDAD",
                "Verificación MFA rechazada: bloqueo temporal vigente",
                "/api/v1/auth/mfa/verify", "POST", clientIp, "FAILURE", userAgent,
                "tb_usuario_mfa", mfa.getUsuarioId());
        throw new ExcepcionApi(
                "MFA bloqueado temporalmente por intentos fallidos. Intenta nuevamente en "
                        + minutos + (minutos == 1 ? " minuto." : " minutos."),
                HttpStatus.LOCKED);
    }

    private boolean codigoValido(Long usuarioId, String secreto, String codigo) {
        if (Totp.verificar(secreto, codigo)) {
            return true;
        }
        return consumirCodigoRecuperacion(usuarioId, codigo);
    }

    private boolean consumirCodigoRecuperacion(Long usuarioId, String codigo) {
        if (codigo == null || codigo.isBlank()) {
            return false;
        }
        String normalizado = codigo.replace(" ", "").replace("-", "").toUpperCase(Locale.ROOT);
        String hash = hashSha256(normalizado);
        Optional<UsuarioMfaRecovery> registro =
                recoveryRepository.findByUsuarioIdAndCodeHashAndUsedAtIsNull(usuarioId, hash);
        if (registro.isEmpty()) {
            return false;
        }
        int consumidos = recoveryRepository.marcarUsadoSiNoUsado(registro.get().getId(), LocalDateTime.now());
        if (consumidos != 1) {
            log.warn("Intento de reutilización de código de recuperación MFA para usuario {}", usuarioId);
            return false;
        }
        return true;
    }

    private Usuario buscarUsuario(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new ExcepcionApi("Cuenta no encontrada", HttpStatus.UNAUTHORIZED));
    }

    private List<String> generarCodigosRecuperacion() {
        Set<String> unicos = new HashSet<>();
        List<String> codigos = new ArrayList<>(CODIGOS_RECUPERACION);
        while (codigos.size() < CODIGOS_RECUPERACION) {
            String codigo = generarCodigoRecuperacion();
            if (unicos.add(codigo)) {
                codigos.add(codigo);
            }
        }
        return codigos;
    }

    private String generarCodigoRecuperacion() {
        StringBuilder codigo = new StringBuilder(LONGITUD_CODIGO_RECUPERACION);
        for (int i = 0; i < LONGITUD_CODIGO_RECUPERACION; i++) {
            codigo.append(ALFABETO_RECUPERACION.charAt(
                    SECURE_RANDOM.nextInt(ALFABETO_RECUPERACION.length())));
        }
        return codigo.toString();
    }

    private String hashSha256(String valor) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(valor.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 no disponible", ex);
        }
    }
}
