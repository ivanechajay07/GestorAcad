package com.gestoracad.security;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Implementación de TOTP (RFC 6238) y Base32 (RFC 4648) sin dependencias
 * externas. Algoritmo HMAC-SHA1, códigos de 6 dígitos y paso de 30 segundos,
 * compatible con Google Authenticator, Authy y aplicaciones equivalentes.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
public final class Totp {

    public static final int DIGITS = 6;
    public static final int STEP_SECONDS = 30;
    public static final int SECRET_BYTES = 20;
    public static final int DEFAULT_WINDOW = 1;

    private static final String ALGORITHM = "HmacSHA1";
    private static final String BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final Pattern CODE_PATTERN = Pattern.compile("\\d{6}");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private Totp() {
    }

    /** Genera un secreto aleatorio criptográficamente seguro de 20 bytes en Base32. */
    public static String generarSecreto() {
        byte[] bytes = new byte[SECRET_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return codificarBase32(bytes);
    }

    /** Codifica bytes en Base32 RFC 4648 sin relleno ({@code =}). */
    public static String codificarBase32(byte[] datos) {
        if (datos == null || datos.length == 0) {
            return "";
        }
        StringBuilder resultado = new StringBuilder((datos.length * 8 + 4) / 5);
        int buffer = 0;
        int bits = 0;
        for (byte b : datos) {
            buffer = (buffer << 8) | (b & 0xFF);
            bits += 8;
            while (bits >= 5) {
                resultado.append(BASE32_ALPHABET.charAt((buffer >> (bits - 5)) & 0x1F));
                bits -= 5;
            }
        }
        if (bits > 0) {
            resultado.append(BASE32_ALPHABET.charAt((buffer << (5 - bits)) & 0x1F));
        }
        return resultado.toString();
    }

    /** Decodifica un secreto Base32, aceptando minúsculas, espacios y relleno. */
    public static byte[] decodificarBase32(String secreto) {
        if (secreto == null) {
            throw new IllegalArgumentException("El secreto no puede ser nulo");
        }
        String limpio = secreto.replace(" ", "").replace("-", "").replace("=", "")
                .toUpperCase(Locale.ROOT);
        if (limpio.isEmpty()) {
            return new byte[0];
        }

        int buffer = 0;
        int bits = 0;
        byte[] salida = new byte[limpio.length() * 5 / 8];
        int indice = 0;
        for (int i = 0; i < limpio.length(); i++) {
            int valor = BASE32_ALPHABET.indexOf(limpio.charAt(i));
            if (valor < 0) {
                throw new IllegalArgumentException("Carácter Base32 inválido: " + limpio.charAt(i));
            }
            buffer = (buffer << 5) | valor;
            bits += 5;
            if (bits >= 8) {
                salida[indice++] = (byte) ((buffer >> (bits - 8)) & 0xFF);
                bits -= 8;
            }
        }
        return salida;
    }

    /** Devuelve el código TOTP para un instante Unix concreto (epoch seconds). */
    public static String codigoEn(String secreto, long epochSecond) {
        return codigoParaContador(secreto, Math.floorDiv(epochSecond, STEP_SECONDS));
    }

    /** Devuelve el código TOTP vigente en este momento. */
    public static String codigoActual(String secreto) {
        return codigoEn(secreto, Instant.now().getEpochSecond());
    }

    /** Verifica un código con una ventana de tolerancia de ±1 paso. */
    public static boolean verificar(String secreto, String codigo) {
        return verificar(secreto, codigo, DEFAULT_WINDOW);
    }

    /** Verifica un código con la ventana indicada, tolerando pasos anteriores y posteriores. */
    public static boolean verificar(String secreto, String codigo, int ventana) {
        return verificarEn(secreto, codigo, Instant.now().getEpochSecond(), ventana);
    }

    /**
     * Verificación determinista para pruebas y validaciones con reloj explícito.
     *
     * @param secreto    secreto Base32
     * @param codigo     código de 6 dígitos recibido
     * @param epochSecond instante de referencia en segundos Unix
     * @param ventana    número de pasos de tolerancia hacia atrás y adelante
     */
    public static boolean verificarEn(String secreto, String codigo, long epochSecond, int ventana) {
        if (secreto == null || secreto.isBlank() || codigo == null) {
            return false;
        }
        String normalizado = codigo.replace(" ", "").trim();
        if (!CODE_PATTERN.matcher(normalizado).matches()) {
            return false;
        }

        int pasos = Math.max(0, ventana);
        long contador = Math.floorDiv(epochSecond, STEP_SECONDS);
        boolean valido = false;
        for (int desplazamiento = -pasos; desplazamiento <= pasos; desplazamiento++) {
            String esperado = codigoParaContador(secreto, contador + desplazamiento);
            valido |= comparacionTiempoConstante(esperado, normalizado);
        }
        return valido;
    }

    /** Construye la URI otpauth:// consumible por aplicaciones autenticadoras. */
    public static String otpauthUri(String issuer, String account, String secreto) {
        String emisor = issuer == null || issuer.isBlank() ? "GestorAcad" : issuer.trim();
        String etiqueta = urlEncode(emisor) + ":" + urlEncode(account == null ? "" : account);
        return "otpauth://totp/" + etiqueta
                + "?secret=" + urlEncode(secreto)
                + "&issuer=" + urlEncode(emisor)
                + "&algorithm=SHA1"
                + "&digits=" + DIGITS
                + "&period=" + STEP_SECONDS;
    }

    static String codigoParaContador(String secreto, long contador) {
        try {
            byte[] clave = decodificarBase32(secreto);
            if (clave.length == 0) {
                throw new IllegalArgumentException("Secreto Base32 vacío");
            }
            byte[] mensaje = ByteBuffer.allocate(Long.BYTES).putLong(contador).array();
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(clave, ALGORITHM));
            byte[] hash = mac.doFinal(mensaje);

            int offset = hash[hash.length - 1] & 0x0F;
            int binario = ((hash[offset] & 0x7F) << 24)
                    | ((hash[offset + 1] & 0xFF) << 16)
                    | ((hash[offset + 2] & 0xFF) << 8)
                    | (hash[offset + 3] & 0xFF);
            int otp = binario % 1_000_000;
            return String.format(Locale.ROOT, "%06d", otp);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("No se pudo calcular el código TOTP", ex);
        }
    }

    private static boolean comparacionTiempoConstante(String esperado, String recibido) {
        if (esperado.length() != recibido.length()) {
            return false;
        }
        int diferencia = 0;
        for (int i = 0; i < esperado.length(); i++) {
            diferencia |= esperado.charAt(i) ^ recibido.charAt(i);
        }
        return diferencia == 0;
    }

    private static String urlEncode(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8).replace("+", "%20");
    }

    /** Compara dos códigos sin cortocircuito temporal (utilidad de seguridad). */
    public static boolean igualdadTiempoConstante(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
}
