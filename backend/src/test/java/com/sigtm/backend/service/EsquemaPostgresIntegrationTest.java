package com.sigtm.backend.service;

import com.sigtm.backend.dto.ConfiguracionRequest;
import com.sigtm.backend.model.Configuracion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifica que el esquema completo se cree sobre PostgreSQL real.
 *
 * <p>Protege dos regresiones: que todas las entidades generen su tabla (incluida
 * {@code configuracion}, que antes fallaba por un tipo de columna exclusivo de
 * MySQL) y que el logo del taller admita textos largos.</p>
 */
@SpringBootTest
@ActiveProfiles("postgres")
@Testcontainers
class EsquemaPostgresIntegrationTest {

    private static final String TEST_JWT_SECRET =
            "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWYwMTIzNDU2Nzg5YWJjZGVmMDEyMzQ1Njc4OWFiY2RlZg==";

    private static final int LOGO_LENGTH = 200_000;

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine")
            .withDatabaseName("sigtm_schema_test")
            .withUsername("sigtm_test")
            .withPassword("sigtm_test");

    @DynamicPropertySource
    static void registerTestProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", POSTGRES::getDriverClassName);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "update");
        registry.add("DB_URL", POSTGRES::getJdbcUrl);
        registry.add("DB_USERNAME", POSTGRES::getUsername);
        registry.add("DB_PASSWORD", POSTGRES::getPassword);
        registry.add("JWT_SECRET", () -> TEST_JWT_SECRET);
        registry.add("app.seed.enabled", () -> "false");
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ConfiguracionService configuracionService;

    @Test
    void creaElEsquemaCompletoYGuardaUnLogoGrande() {
        Integer tablas = jdbcTemplate.queryForObject(
                "select count(*) from information_schema.tables where table_schema = 'public'",
                Integer.class);
        assertNotNull(tablas);
        assertTrue(tablas >= 40, "Se esperaban al menos 40 tablas y se crearon " + tablas);

        Integer configuracion = jdbcTemplate.queryForObject(
                "select count(*) from configuracion", Integer.class);
        assertEquals(0, configuracion);

        String tipoLogo = jdbcTemplate.queryForObject(
                "select data_type from information_schema.columns "
                        + "where table_schema = 'public' and table_name = 'configuracion' and column_name = 'taller_logo'",
                String.class);
        assertEquals("text", tipoLogo, "El logo debe almacenarse como TEXT en PostgreSQL");

        Configuracion porDefecto = configuracionService.obtenerConfiguracion();
        assertNotNull(porDefecto.getTallerNombre());

        String logo = "data:image/png;base64," + "A".repeat(LOGO_LENGTH);
        Configuracion guardada = configuracionService.actualizar(new ConfiguracionRequest(
                "Taller PostgreSQL", logo, "20123456789", "Av. Siempre Viva 123", "999888777",
                "taller@example.com", "Lun-Vie 9-18", "GMAIL", "taller@example.com",
                "smtp.gmail.com", 587, "STARTTLS", true, true, true, true));

        assertEquals(logo.length(), guardada.getTallerLogo().length());
        assertEquals(logo, configuracionService.obtenerConfiguracion().getTallerLogo());
    }
}
