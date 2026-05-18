package com.ms.pago.pago.dto;

import lombok.Builder;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data @Builder
public class PagoResponseDTO {
    private Long id;
    private Long pedidoId;
    private BigDecimal monto;
    private String metodoPago;
    private String estado;
    private String codigoTransaccion;
    private String mensajeRespuesta;
    private LocalDateTime procesadoEn;
}
