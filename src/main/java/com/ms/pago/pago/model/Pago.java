package com.ms.pago.pago.model;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;


@Entity
@Table(name = "pago")
@Data
@NoArgsConstructor @AllArgsConstructor @Builder
public class Pago {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "pedido_id", nullable = false, unique = true)
    private Long pedidoId;          // [REF LOGICA] → ms‑pedidos.pedido.id

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal monto;

    @Enumerated(EnumType.STRING)
    @Column(name = "metodo_pago", nullable = false)
    private MetodoPago metodoPago;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoPago estado = EstadoPago.PENDIENTE;

    @Column(name = "codigo_transaccion", unique = true)
    private String codigoTransaccion;

    @Column(name = "mensaje_respuesta")
    private String mensajeRespuesta;

    @Column(name = "procesado_en")
    private LocalDateTime procesadoEn;

    @Column(name = "creado_en", nullable = false)
    @Builder.Default
    private LocalDateTime creadoEn = LocalDateTime.now();

    @OneToMany(mappedBy = "pago", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<IntentoPago> intentos = new ArrayList<>();

    public enum MetodoPago { TARJETA_CREDITO, TARJETA_DEBITO, TRANSFERENCIA, PAYPAL }
    public enum EstadoPago { PENDIENTE, APROBADO, RECHAZADO, REEMBOLSADO }
}
