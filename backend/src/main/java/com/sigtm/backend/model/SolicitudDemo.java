package com.sigtm.backend.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Solicitud comercial de demostración enviada desde el login público.
 *
 * <p>No crea una cuenta de usuario: registra el contacto del dueño o encargado
 * del taller para que el equipo comercial lo atienda. Se conserva el plan de
 * interés y el estado de gestión.</p>
 */
@Entity
@Table(name = "solicitudes_demo")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SolicitudDemo extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String nombre;

    @Column(nullable = false, length = 150)
    private String taller;

    @Column(nullable = false, length = 30)
    private String whatsapp;

    @Column(nullable = false, length = 150)
    private String email;

    @Column(length = 60)
    private String plan;

    @Column(length = 500)
    private String mensaje;

    @Builder.Default
    @Column(nullable = false, length = 20)
    private String estado = "NUEVA";
}
