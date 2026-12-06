package com.sigtm.backend.health;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Comprueba que el directorio de imágenes de recepción existe y admite escritura.
 *
 * <p>Es especialmente útil en despliegues como Render, donde el sistema de archivos
 * puede ser efímero si no se monta un disco persistente. Si el directorio no se puede
 * crear o escribir, el estado de salud queda en {@code DOWN}.</p>
 */
@Component("uploads")
public class UploadsHealthIndicator implements HealthIndicator {

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    @Override
    public Health health() {
        Path ruta = Paths.get(uploadDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(ruta);
            if (Files.isWritable(ruta)) {
                return Health.up()
                        .withDetail("path", ruta.toString())
                        .build();
            }
            return Health.down()
                    .withDetail("path", ruta.toString())
                    .withDetail("motivo", "El directorio no es escribible")
                    .build();
        } catch (IOException ex) {
            return Health.down(ex)
                    .withDetail("path", ruta.toString())
                    .build();
        }
    }
}
