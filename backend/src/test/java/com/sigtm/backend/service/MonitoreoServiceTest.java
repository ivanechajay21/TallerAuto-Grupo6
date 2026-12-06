package com.sigtm.backend.service;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.health.registry.DefaultHealthContributorRegistry;

import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MonitoreoServiceTest {

    @Test
    @DisplayName("resume salud, JVM, base de datos y HTTP")
    void resumeMetricasDelPanel() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        Gauge.builder("process.uptime", () -> 120.0).register(registry);
        Gauge.builder("system.cpu.usage", () -> 0.25).register(registry);
        Gauge.builder("jvm.memory.used", () -> 100.0).tag("area", "heap").register(registry);
        Gauge.builder("jvm.memory.max", () -> 1000.0).tag("area", "heap").register(registry);
        Gauge.builder("hikaricp.connections.active", () -> 2.0).register(registry);
        Gauge.builder("hikaricp.connections.max", () -> 10.0).register(registry);
        Gauge.builder("hikaricp.connections.idle", () -> 8.0).register(registry);
        Gauge.builder("hikaricp.connections.pending", () -> 0.0).register(registry);

        Timer ok = Timer.builder("http.server.requests").tag("status", "200").register(registry);
        ok.record(10, TimeUnit.MILLISECONDS);
        Timer error = Timer.builder("http.server.requests").tag("status", "500").register(registry);
        error.record(20, TimeUnit.MILLISECONDS);

        DefaultHealthContributorRegistry healthRegistry = new DefaultHealthContributorRegistry();
        healthRegistry.registerContributor("db", (HealthIndicator) () -> Health.up().build());
        healthRegistry.registerContributor("uploads", (HealthIndicator) () -> Health.up().build());

        Map<String, Object> resumen = new MonitoreoService(registry, healthRegistry).resumen();

        assertEquals("UP", resumen.get("estado"));
        Map<String, Object> componentes = mapa(resumen, "componentes");
        assertEquals("UP", componentes.get("db"));
        assertEquals("UP", componentes.get("uploads"));

        Map<String, Object> aplicacion = mapa(resumen, "aplicacion");
        assertEquals(120.0, numero(aplicacion, "uptimeSegundos"), 0.01);
        assertEquals(0.25, numero(aplicacion, "cpu"), 0.01);
        assertEquals(100.0, numero(aplicacion, "memoriaUsada"), 0.01);
        assertEquals(900.0, numero(aplicacion, "memoriaLibre"), 0.01);

        Map<String, Object> baseDatos = mapa(resumen, "basedatos");
        assertEquals(2.0, numero(baseDatos, "conexionesActivas"), 0.01);

        Map<String, Object> http = mapa(resumen, "http");
        assertEquals(2, numero(http, "peticionesTotales"), 0.01);
        assertEquals(1, numero(http, "errores5xx"), 0.01);
        assertEquals(15.0, numero(http, "latenciaPromedioMs"), 0.01);
    }

    @Test
    @DisplayName("marca el estado general como DOWN si un componente falla")
    void estadoGeneralDownSiUnComponenteFalla() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        DefaultHealthContributorRegistry healthRegistry = new DefaultHealthContributorRegistry();
        healthRegistry.registerContributor("db", (HealthIndicator) () -> Health.up().build());
        healthRegistry.registerContributor("uploads", (HealthIndicator) () -> Health.down().build());

        Map<String, Object> resumen = new MonitoreoService(registry, healthRegistry).resumen();

        assertEquals("DOWN", resumen.get("estado"));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> mapa(Map<String, Object> resumen, String clave) {
        return (Map<String, Object>) resumen.get(clave);
    }

    private double numero(Map<String, Object> mapa, String clave) {
        return ((Number) mapa.get(clave)).doubleValue();
    }
}
