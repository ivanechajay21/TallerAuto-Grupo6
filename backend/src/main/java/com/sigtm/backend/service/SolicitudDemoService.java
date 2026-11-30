package com.sigtm.backend.service;

import com.sigtm.backend.dto.CrearSolicitudDemoRequest;
import com.sigtm.backend.model.SolicitudDemo;
import com.sigtm.backend.repository.SolicitudDemoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Registra las solicitudes comerciales de demostración enviadas desde el login.
 *
 * <p>Estas solicitudes no crean usuarios ni otorgan acceso al sistema: son leads
 * para el equipo comercial. Cada registro queda auditado con el plan de interés.</p>
 */
@Service
@RequiredArgsConstructor
public class SolicitudDemoService {

    private final SolicitudDemoRepository repository;
    private final AuditoriaService auditoriaService;

    /**
     * Guarda una solicitud de demostración.
     *
     * @param request datos de contacto y plan de interés
     * @return la solicitud persistida
     */
    @Transactional
    public SolicitudDemo crear(CrearSolicitudDemoRequest request) {
        SolicitudDemo solicitud = SolicitudDemo.builder()
                .nombre(request.nombre().trim())
                .taller(request.taller().trim())
                .whatsapp(request.whatsapp().trim())
                .email(request.email().trim().toLowerCase(java.util.Locale.ROOT))
                .plan(limpiar(request.plan()))
                .mensaje(limpiar(request.mensaje()))
                .estado("NUEVA")
                .build();
        SolicitudDemo guardada = repository.save(solicitud);
        auditoriaService.registrar("CREATE", "SOLICITUD_DEMO", guardada.getId(),
                "Solicitud de demo de " + guardada.getTaller() + " (" + guardada.getEmail() + ")");
        return guardada;
    }

    /** Lista las solicitudes de demo de la más reciente a la más antigua. */
    @Transactional(readOnly = true)
    public List<SolicitudDemo> listar() {
        return repository.findAllByOrderByCreatedAtDesc();
    }

    private String limpiar(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
