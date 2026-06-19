package com.ms.pago.pago.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * DTO de respuesta que contiene los detalles completos de un pago procesado.
 *
 * Esta clase es devuelta por todos los endpoints de consulta de pagos y contiene
 * toda la información del pago, incluyendo resultado de procesamiento, código de
 * transacción y timestamps.
 *
 * Estados posibles:
 * - PENDIENTE: Pago creado pero no procesado aún
 * - APROBADO: Pago procesado exitosamente (monto ≤ 1,000,000)
 * - RECHAZADO: Pago rechazado (monto > 1,000,000 o error en procesamiento)
 * - REEMBOLSADO: Pago reembolsado (futuro)
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(
        title = "PagoResponseDTO",
        description = "Datos completos de un pago processado o consultado",
        example = """
        {
          "id": 1,
          "pedidoId": 12345,
          "monto": 500000.00,
          "metodoPago": "TARJETA_CREDITO",
          "estado": "APROBADO",
          "codigoTransaccion": "ABC123DEF456",
          "mensajeRespuesta": "Pago aprobado exitosamente",
          "procesadoEn": "2025-06-19T15:30:45"
        }
        """
)
public class PagoResponseDTO {

    @Schema(
            description = "Identificador único del pago (generado por la base de datos)",
            example = "1",
            requiredMode = Schema.RequiredMode.REQUIRED
    )
    private Long id;

    @Schema(
            description = "Identificador del pedido asociado a este pago",
            example = "12345",
            requiredMode = Schema.RequiredMode.REQUIRED
    )
    private Long pedidoId;

    @Schema(
            description = "Monto del pago en CLP (Pesos Chilenos)",
            example = "500000.00",
            requiredMode = Schema.RequiredMode.REQUIRED
    )
    private BigDecimal monto;

    @Schema(
            description = "Método de pago utilizado",
            example = "TARJETA_CREDITO",
            requiredMode = Schema.RequiredMode.REQUIRED,
            allowableValues = {"TARJETA_CREDITO", "TARJETA_DEBITO", "TRANSFERENCIA", "PAYPAL"}
    )
    private String metodoPago;

    @Schema(
            description = "Estado actual del pago. Posibles valores: PENDIENTE, APROBADO, RECHAZADO, REEMBOLSADO",
            example = "APROBADO",
            requiredMode = Schema.RequiredMode.REQUIRED,
            allowableValues = {"PENDIENTE", "APROBADO", "RECHAZADO", "REEMBOLSADO"}
    )
    private String estado;

    @Schema(
            description = "Código de transacción único generado al procesar el pago. Útil para rastreo y auditoría",
            example = "ABC123DEF456",
            requiredMode = Schema.RequiredMode.NOT_REQUIRED
    )
    private String codigoTransaccion;

    @Schema(
            description = "Mensaje de respuesta del procesamiento. Contiene razón de aprobación o rechazo",
            example = "Pago aprobado exitosamente",
            requiredMode = Schema.RequiredMode.NOT_REQUIRED
    )
    private String mensajeRespuesta;

    @Schema(
            description = "Timestamp del procesamiento del pago (en UTC). Null si el pago aún está pendiente",
            example = "2025-06-19T15:30:45",
            requiredMode = Schema.RequiredMode.NOT_REQUIRED
    )
    private LocalDateTime procesadoEn;
}