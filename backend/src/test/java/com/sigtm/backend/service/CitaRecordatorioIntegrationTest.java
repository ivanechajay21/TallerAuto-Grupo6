package com.sigtm.backend.service;

import com.sigtm.backend.model.Cita;
import com.sigtm.backend.model.Cliente;
import com.sigtm.backend.model.Vehiculo;
import com.sigtm.backend.repository.CitaRepository;
import com.sigtm.backend.repository.ClienteRepository;
import com.sigtm.backend.repository.VehiculoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * Regresión del recordatorio diario de citas.
 *
 * <p>Antes fallaba con {@code LazyInitializationException} porque el método
 * programado leía {@code customer} y {@code vehicle} fuera de una transacción.
 * Esta prueba usa PostgreSQL real y una cita de mañana para comprobar que el
 * procesamiento completo termina sin errores.</p>
 */
@SpringBootTest
@ActiveProfiles("postgres")
@Testcontainers
class CitaRecordatorioIntegrationTest {

    private static final String TEST_JWT_SECRET =
            "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWYwMTIzNDU2Nzg5YWJjZGVmMDEyMzQ1Njc4OWFiY2RlZg==";

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine")
            .withDatabaseName("sigtm_recordatorio_test")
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

    @Autowired private ClienteRepository clientes;
    @Autowired private VehiculoRepository vehiculos;
    @Autowired private CitaRepository citas;
    @Autowired private CitaRecordatorioService recordatorios;

    @Test
    void procesaLaAgendaDeMananaSinErroresDeCargaPerezosa() {
        Cliente cliente = clientes.save(Cliente.builder()
                .documentNumber("70000001")
                .firstName("Cliente")
                .lastName("Recordatorio")
                .build());
        Vehiculo vehiculo = vehiculos.save(Vehiculo.builder()
                .plate("REC-001")
                .brand("Toyota")
                .model("Yaris")
                .customer(cliente)
                .build());
        citas.save(Cita.builder()
                .customer(cliente)
                .vehicle(vehiculo)
                .appointmentDate(LocalDate.now().plusDays(1))
                .appointmentTime(LocalTime.of(9, 0))
                .requestedService("Mantenimiento preventivo")
                .priority("NORMAL")
                .status("PENDING")
                .build());

        assertDoesNotThrow(() -> recordatorios.enviarRecordatorios());
    }
}
