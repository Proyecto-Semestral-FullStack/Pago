package com.ms.pago.pago.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "intento_pago")
@Data @NoArgsConstructor @AllArgsConstructor @Builder

public class IntentoPago {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pago_id", nullable = false)
    private Pago pago;

    @Column(name = "numero_intento", nullable = false)
    private Integer numeroIntento = 1;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ResultadoIntento resultado;

    @Column(name = "detalle_error")
    private String detalleError;

    @Column(name = "intentado_en", nullable = false)
    @Builder.Default
    private LocalDateTime intentadoEn = LocalDateTime.now();

    public enum ResultadoIntento { APROBADO, RECHAZADO, ERROR, TIMEOUT }
}
