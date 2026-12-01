package com.gestoracad.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pruebas de TOTP (RFC 6238) y Base32 (RFC 4648).
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
class TotpTest {

    /** Secreto ASCII usado por los vectores oficiales de RFC 6238. */
    private static final String SECRETO_RFC = Totp.codificarBase32(
            "12345678901234567890".getBytes(StandardCharsets.US_ASCII));

    @Test
    @DisplayName("Base32 codifica y decodifica el secreto de los vectores RFC 6238")
    void base32RoundTrip() {
        assertEquals("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", SECRETO_RFC);
        assertEquals("12345678901234567890", new String(
                Totp.decodificarBase32(SECRETO_RFC), StandardCharsets.US_ASCII));
        assertEquals(SECRETO_RFC, Totp.codificarBase32(Totp.decodificarBase32(SECRETO_RFC)));
    }

    @Test
    @DisplayName("TOTP reproduce los vectores RFC 6238 truncados a 6 dígitos")
    void vectoresRfc6238() {
        assertEquals("287082", Totp.codigoEn(SECRETO_RFC, 59L));
        assertEquals("081804", Totp.codigoEn(SECRETO_RFC, 1_111_111_109L));
        assertEquals("050471", Totp.codigoEn(SECRETO_RFC, 1_111_111_111L));
        assertEquals("005924", Totp.codigoEn(SECRETO_RFC, 1_234_567_890L));
        assertEquals("279037", Totp.codigoEn(SECRETO_RFC, 2_000_000_000L));
        assertEquals("353130", Totp.codigoEn(SECRETO_RFC, 20_000_000_000L));
    }

    @Test
    @DisplayName("verificarEn tolera ±1 paso y rechaza códigos fuera de la ventana")
    void ventanaDeTolerancia() {
        long instante = 1_234_567_890L;
        String codigo = Totp.codigoEn(SECRETO_RFC, instante);

        assertTrue(Totp.verificarEn(SECRETO_RFC, codigo, instante, 1));
        assertTrue(Totp.verificarEn(SECRETO_RFC, codigo, instante + Totp.STEP_SECONDS, 1));
        assertTrue(Totp.verificarEn(SECRETO_RFC, codigo, instante - Totp.STEP_SECONDS, 1));
        assertFalse(Totp.verificarEn(SECRETO_RFC, codigo, instante + (Totp.STEP_SECONDS * 2L), 1));
    }

    @Test
    @DisplayName("Rechaza códigos nulos, vacíos, con letras o de longitud incorrecta")
    void rechazaCodigosInvalidos() {
        assertFalse(Totp.verificarEn(SECRETO_RFC, null, 59L, 1));
        assertFalse(Totp.verificarEn(SECRETO_RFC, "", 59L, 1));
        assertFalse(Totp.verificarEn(SECRETO_RFC, "28708", 59L, 1));
        assertFalse(Totp.verificarEn(SECRETO_RFC, "2870821", 59L, 1));
        assertFalse(Totp.verificarEn(SECRETO_RFC, "abcdef", 59L, 1));
        assertFalse(Totp.verificarEn(SECRETO_RFC, "000000", 59L, 0));
    }

    @Test
    @DisplayName("Un secreto Base32 inválido no permite calcular ni validar códigos")
    void secretoInvalidoFalla() {
        assertThrows(IllegalArgumentException.class, () -> Totp.decodificarBase32("NO-VALIDO-1"));
        assertThrows(IllegalArgumentException.class,
                () -> Totp.verificarEn("A", "123456", 59L, 1));
        assertFalse(Totp.verificarEn("", "123456", 59L, 1));
    }

    @Test
    @DisplayName("El secreto generado tiene 20 bytes y es Base32 decodificable")
    void generaSecretoSeguro() {
        String secreto = Totp.generarSecreto();
        assertEquals(32, secreto.length());
        assertEquals(Totp.SECRET_BYTES, Totp.decodificarBase32(secreto).length);
    }

    @Test
    @DisplayName("La URI otpauth incluye emisor, cuenta, secreto y parámetros TOTP")
    void construyeUriOtpauth() {
        String uri = Totp.otpauthUri("Gestor Académico", "admin@gestoracad.edu", SECRETO_RFC);

        assertTrue(uri.startsWith("otpauth://totp/Gestor%20Acad%C3%A9mico:admin%40gestoracad.edu?"));
        assertTrue(uri.contains("secret=" + SECRETO_RFC));
        assertTrue(uri.contains("issuer=Gestor%20Acad%C3%A9mico"));
        assertTrue(uri.contains("algorithm=SHA1"));
        assertTrue(uri.contains("digits=6"));
        assertTrue(uri.contains("period=30"));
    }
}
