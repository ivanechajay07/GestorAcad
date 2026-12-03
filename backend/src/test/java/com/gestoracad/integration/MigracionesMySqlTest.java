package com.gestoracad.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Valida el esquema real de MySQL aplicando todas las migraciones Flyway
 * (V1-V34) sobre un contenedor efímero.
 * <p>
 * La suite habitual usa H2 con Flyway deshabilitado, por lo que esta es la
 * única prueba que ejercita el DDL/DML específico de MySQL. Se omite
 * automáticamente cuando Docker no está disponible para no romper la
 * ejecución local.
 *
 * @author Equipo de Desarrollo Gestor Académico
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.flyway.enabled=true",
                "spring.flyway.out-of-order=true",
                "spring.jpa.hibernate.ddl-auto=validate",
                "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MySQLDialect",
                "spring.jpa.show-sql=false",
                "management.health.mail.enabled=false",
                "application.notifications.email.enabled=false",
                "spring.mail.host="
        })
class MigracionesMySqlTest {

    private static final String MYSQL_IMAGE = "mysql:8.0";
    private static final int EXPECTED_MAX_VERSION = 34;
    private static final int EXPECTED_APPLIED_MIGRATIONS = 36;

    @Container
    @ServiceConnection
    static final MySQLContainer<?> MYSQL =
            new MySQLContainer<>(DockerImageName.parse(MYSQL_IMAGE))
                    // Mismo ajuste que docker-compose: V1 crea triggers y MySQL 8
                    // exige esta bandera cuando el binlog está habilitado.
                    .withCommand("--log-bin-trust-function-creators=1")
                    .withDatabaseName("gestoracad_migrations")
                    .withUsername("gestoracad")
                    .withPassword("gestoracad");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Flyway aplica V1–V33 sin fallos sobre MySQL 8 real")
    void flywayAplicaTodasLasMigracionesSinFallos() {
        Integer failed = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE success = 0", Integer.class);
        assertEquals(0, failed, "No debe existir ninguna migración fallida en flyway_schema_history");

        Integer applied = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE success = 1 AND type = 'SQL'", Integer.class);
        assertEquals(EXPECTED_APPLIED_MIGRATIONS, applied,
                "Deben haberse aplicado las migraciones versionadas más los seeds correctivos V10.1 y V31.1 hasta V34");

        Integer seedAplicado = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '10.1' AND success = 1",
                Integer.class);
        assertEquals(1, seedAplicado, "El seed correctivo V10.1 debe estar registrado en el historial");

        Long maxVersion = jdbcTemplate.queryForObject(
                "SELECT MAX(CAST(version AS UNSIGNED)) FROM flyway_schema_history WHERE version IS NOT NULL",
                Long.class);
        assertEquals(EXPECTED_MAX_VERSION, maxVersion,
                "La versión máxima registrada por Flyway debe ser 34");
    }

    @Test
    @DisplayName("Las migraciones crean las columnas nuevas esperadas")
    void existenColumnasNuevas() {
        assertColumnExists("tb_actas", "hash_firma");
        assertColumnExists("tb_solicitudes_academicas", "seccion_destino_id");
        assertColumnExists("tb_docente_asignaciones", "seccion_id");
        assertColumnExists("tb_solicitudes_docente", "origen_id");
        assertColumnExists("tb_recuperacion_contrasena", "token_hash");
        assertColumnExists("tb_recuperacion_contrasena", "usado_at");
        assertColumnExists("tb_usuarios", "token_version");
        assertColumnExists("tb_usuarios", "ultima_conexion");
        assertColumnExists("tb_usuarios", "avatar");
        assertColumnExists("tb_usuario_mfa", "secret_base32");
        assertColumnExists("tb_usuario_mfa", "enabled");
        assertColumnExists("tb_usuario_mfa", "failed_attempts");
        assertColumnExists("tb_usuario_mfa", "locked_until");
        assertColumnExists("tb_usuario_mfa_recovery", "code_hash");
        assertColumnExists("tb_usuario_mfa_recovery", "used_at");
    }

    @Test
    @DisplayName("El esquema contiene las tablas clave del dominio académico")
    void existenTablasClave() {
        assertTableExists("tb_estudiantes");
        assertTableExists("tb_actas_detalle");
        assertTableExists("tb_matriculas");
        assertTableExists("tb_usuario_mfa");
        assertTableExists("tb_usuario_mfa_recovery");
    }

    @Test
    @DisplayName("Los datos semilla dejan las asignaciones activas vinculadas a una sección")
    void noHayAsignacionesActivasSinSeccion() {
        Integer sinSeccion = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tb_docente_asignaciones WHERE is_active = 1 AND seccion_id IS NULL",
                Integer.class);
        assertEquals(0, sinSeccion,
                "Las asignaciones docentes activas no deben quedar sin seccion_id tras V30");
    }

    @Test
    @DisplayName("Los estudiantes MATRICULADO tienen matrícula activa en el periodo actual")
    void estudiantesMatriculadosTienenMatriculaVigente() {
        Integer inconsistentes = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                  FROM tb_estudiantes e
                 WHERE e.estado_matricula = 'MATRICULADO'
                   AND e.is_active = 1
                   AND NOT EXISTS (
                       SELECT 1
                         FROM tb_matriculas m
                         JOIN tb_secciones s ON s.id = m.seccion_id
                         JOIN tb_periodos_academicos p ON p.id = s.periodo_id
                        WHERE m.estudiante_id = e.id
                          AND m.is_active = 1
                          AND m.estado = 'MATRICULADO'
                          AND p.es_actual = 1
                          AND p.is_active = 1
                   )
                """, Integer.class);
        assertEquals(0, inconsistentes,
                "V29 debe dejar sin estudiantes MATRICULADO sin matrícula activa en el periodo actual");
    }

    private void assertColumnExists(String table, String column) {
        Integer count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                  FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE()
                   AND TABLE_NAME = ?
                   AND COLUMN_NAME = ?
                """, Integer.class, table, column);
        assertTrue(count != null && count > 0,
                "Debe existir la columna " + table + "." + column);
    }

    private void assertTableExists(String table) {
        Integer count = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                  FROM information_schema.TABLES
                 WHERE TABLE_SCHEMA = DATABASE()
                   AND TABLE_NAME = ?
                """, Integer.class, table);
        assertTrue(count != null && count > 0,
                "Debe existir la tabla " + table);
    }
}
