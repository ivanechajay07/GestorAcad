package com.gestoracad.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pruebas del proveedor JWT: claim de versión y tipos de token.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
class ProveedorTokenJwtTest {

    private static final String SECRET =
            "clave-de-prueba-suficientemente-larga-para-hs256-gestoracad-2026";

    private ProveedorTokenJwt proveedor;

    @BeforeEach
    void setUp() {
        proveedor = new ProveedorTokenJwt();
        ReflectionTestUtils.setField(proveedor, "secretKey", SECRET);
        ReflectionTestUtils.setField(proveedor, "jwtExpirationMs", 3_600_000L);
        ReflectionTestUtils.setField(proveedor, "refreshExpirationMs", 604_800_000L);
        ReflectionTestUtils.setField(proveedor, "mfaExpirationMs", 300_000L);
    }

    @Test
    @DisplayName("El access token incluye tipo access y la versión indicada")
    void accessTokenIncluyeVersion() {
        String token = proveedor.generateToken("admin.rectoria", 7);

        assertTrue(proveedor.validateToken(token));
        assertEquals("admin.rectoria", proveedor.extractUsername(token));
        assertEquals(ProveedorTokenJwt.TIPO_ACCESO, proveedor.extractTipoToken(token));
        assertEquals(7, proveedor.extractVersion(token));
    }

    @Test
    @DisplayName("El refresh token incluye tipo refresh, jti y versión")
    void refreshTokenIncluyeVersionYJti() {
        String token = proveedor.generateRefreshToken("admin.rectoria", 3);

        assertTrue(proveedor.validateToken(token));
        assertEquals(ProveedorTokenJwt.TIPO_REFRESCO, proveedor.extractTipoToken(token));
        assertEquals(3, proveedor.extractVersion(token));
        assertTrue(proveedor.extractJti(token) != null && !proveedor.extractJti(token).isBlank());
    }

    @Test
    @DisplayName("El token MFA es de tipo mfa y expira en unos 5 minutos")
    void mfaTokenTipoYVigenciaCorta() {
        long antes = System.currentTimeMillis();
        String token = proveedor.generateMfaToken("admin.rectoria", 2);

        assertTrue(proveedor.validateToken(token));
        assertEquals(ProveedorTokenJwt.TIPO_MFA, proveedor.extractTipoToken(token));
        assertEquals(2, proveedor.extractVersion(token));

        Date expiracion = proveedor.extractExpiration(token);
        long duracion = expiracion.getTime() - antes;
        assertTrue(duracion > 290_000L && duracion <= 310_000L,
                "El token MFA debe vivir aproximadamente 5 minutos");
    }
}
