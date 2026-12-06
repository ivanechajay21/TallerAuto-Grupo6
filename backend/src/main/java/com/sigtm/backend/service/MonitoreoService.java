package com.sigtm.backend.service;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthContributors;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.health.registry.HealthContributorRegistry;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Construye un resumen de salud y rendimiento para el módulo de monitoreo del frontend.
 *
 * <p>Combina el estado agregado de Actuator con las métricas de Micrometer. El resumen
 * está pensado para usuarios con permiso de auditoría, no para exponerlo públicamente.</p>
 */
@Service
@RequiredArgsConstructor
public class MonitoreoService {

    private final MeterRegistry meterRegistry;
    private final HealthContributorRegistry healthContributorRegistry;

    /**
     * Devuelve el estado, los componentes de salud, la JVM, la base de datos y HTTP.
     *
     * @return mapa con la información del panel de monitoreo
     */
    public Map<String, Object> resumen() {
        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("timestamp", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));

        Map<String, String> componentes = new LinkedHashMap<>();
        String estado = "UNKNOWN";
        try {
            for (HealthContributors.Entry entry : healthContributorRegistry) {
                if (!(entry.contributor() instanceof HealthIndicator indicador)) {
                    continue;
                }
                Health salud = indicador.health();
                String codigo = salud.getStatus().getCode();
                componentes.put(entry.name(), codigo);
                estado = agregarEstado(estado, codigo);
            }
        } catch (RuntimeException ex) {
            estado = "DOWN";
        }
        respuesta.put("estado", estado);
        respuesta.put("componentes", componentes);

        double memoriaUsada = sumGauge("jvm.memory.used", "area", "heap");
        double memoriaMaxima = sumGauge("jvm.memory.max", "area", "heap");

        Map<String, Object> aplicacion = new LinkedHashMap<>();
        aplicacion.put("uptimeSegundos", Math.max(0, gauge("process.uptime")));
        aplicacion.put("cpu", Math.max(0, gauge("system.cpu.usage")));
        aplicacion.put("memoriaUsada", memoriaUsada);
        aplicacion.put("memoriaMaxima", memoriaMaxima);
        aplicacion.put("memoriaLibre", Math.max(0, memoriaMaxima - memoriaUsada));
        respuesta.put("aplicacion", aplicacion);

        Map<String, Object> baseDatos = new LinkedHashMap<>();
        baseDatos.put("conexionesActivas", Math.max(0, gauge("hikaricp.connections.active")));
        baseDatos.put("conexionesMaximas", Math.max(0, gauge("hikaricp.connections.max")));
        baseDatos.put("conexionesLibres", Math.max(0, gauge("hikaricp.connections.idle")));
        baseDatos.put("conexionesPendientes", Math.max(0, gauge("hikaricp.connections.pending")));
        respuesta.put("basedatos", baseDatos);

        respuesta.put("http", resumenHttp());
        return respuesta;
    }

    private Map<String, Object> resumenHttp() {
        Collection<Timer> timers = meterRegistry.find("http.server.requests").timers();
        long total = 0;
        long errores5xx = 0;
        long errores4xx = 0;
        double tiempoTotalMs = 0;
        double maximaMs = 0;

        for (Timer timer : timers) {
            long conteo = timer.count();
            total += conteo;
            tiempoTotalMs += timer.totalTime(TimeUnit.MILLISECONDS);
            maximaMs = Math.max(maximaMs, timer.max(TimeUnit.MILLISECONDS));

            String status = timer.getId().getTag("status");
            if (status != null && status.startsWith("5")) {
                errores5xx += conteo;
            } else if (status != null && status.startsWith("4")) {
                errores4xx += conteo;
            }
        }

        Map<String, Object> http = new LinkedHashMap<>();
        http.put("peticionesTotales", total);
        http.put("errores5xx", errores5xx);
        http.put("errores4xx", errores4xx);
        http.put("latenciaPromedioMs", total == 0 ? 0 : tiempoTotalMs / total);
        http.put("latenciaMaximaMs", maximaMs);
        return http;
    }

    private String agregarEstado(String actual, String nuevo) {
        return prioridad(nuevo) > prioridad(actual) ? nuevo : actual;
    }

    private int prioridad(String estado) {
        return switch (estado) {
            case "DOWN" -> 3;
            case "OUT_OF_SERVICE" -> 2;
            case "UP" -> 1;
            default -> 0;
        };
    }

    private double gauge(String nombre) {
        Gauge gauge = meterRegistry.find(nombre).gauge();
        if (gauge == null) {
            return 0;
        }
        double valor = gauge.value();
        return Double.isFinite(valor) ? valor : 0;
    }

    private double sumGauge(String nombre, String etiqueta, String valorEtiqueta) {
        return meterRegistry.find(nombre).tag(etiqueta, valorEtiqueta).gauges().stream()
                .mapToDouble(gauge -> {
                    double valor = gauge.value();
                    return Double.isFinite(valor) ? valor : 0;
                })
                .sum();
    }
}
