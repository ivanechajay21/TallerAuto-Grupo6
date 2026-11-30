package com.sigtm.backend.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Nota de crédito emitida para anular un comprobante ya pagado.
 *
 * <p>Se persiste en la tabla notas_credito y referencia obligatoriamente a la factura o
 * boleta que anula, por el importe total de esta. Conserva el motivo de la anulación y
 * el usuario que la emitió, de modo que el comprobante original permanece trazable.</p>
 */
@Entity
@Table(name = "notas_credito",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_nota_credito_numero",
                columnNames = {"numero"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotaCredito extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "numero", nullable = false, length = 40)
    private String number; // NC- seguido de la serie y correlativo del comprobante

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "factura_id", nullable = false)
    @JsonIgnore
    private Factura invoice;

    @Column(name = "motivo", nullable = false, length = 500)
    private String reason;

    @Column(name = "importe", nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Builder.Default
    @Column(name = "fecha_emision", nullable = false)
    private LocalDateTime issuedAt = LocalDateTime.now();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    @JsonIgnore
    private Usuario issuedBy;

    @Builder.Default
    @Column(name = "estado", nullable = false, length = 20)
    private String status = "EMITIDA"; // EMITIDA

    /**
     * Garantiza que toda nota persistida tenga fecha de emisión y estado, incluso si
     * se construye con el builder sin indicarlos.
     */
    @PrePersist
    public void prePersist() {
        if (this.issuedAt == null) {
            this.issuedAt = LocalDateTime.now();
        }
        if (this.status == null || this.status.isBlank()) {
            this.status = "EMITIDA";
        }
    }
}
