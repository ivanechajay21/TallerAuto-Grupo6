package com.sigtm.backend.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Token de un solo uso para verificar el correo de una cuenta autoregistrada.
 *
 * <p>Se persiste en la tabla {@code tokens_verificacion_cuenta} asociado al
 * usuario. El token que viaja por correo no se almacena en claro: se guarda su
 * hash SHA-256. Una cuenta permanece inactiva hasta que se consume un token
 * vigente.</p>
 */
@Entity
@Table(name = "tokens_verificacion_cuenta")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TokenVerificacionCuenta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "token", nullable = false, unique = true, length = 64)
    private String token;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    @JsonIgnore
    private Usuario user;

    @Column(name = "fecha_expiracion", nullable = false)
    private LocalDateTime expiryDate;

    @Builder.Default
    @Column(name = "usado", nullable = false)
    private boolean used = false;

    /**
     * Indica si el token sigue siendo utilizable.
     *
     * @return {@code true} si no fue consumido y su fecha de expiración está vigente
     */
    public boolean isValid() {
        return !used && expiryDate != null && expiryDate.isAfter(LocalDateTime.now());
    }
}
