package com.ms.pago.pago.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * DTO de solicitud para crear y procesar un pago.
 *
 * Contiene los datos mínimos requeridos para iniciar el procesamiento de un pago
 * asociado a un pedido. Incluye validaciones en tiempo de compilación (Bean Validation).
 *
 * Reglas de negocio documentadas:
 * - El ID del pedido debe ser único (no puede existir otro pago para el mismo pedido)
 * - El monto debe ser mayor a 0
 * - El monto máximo permitido es 1,000,000
 * - El método de pago debe ser válido (enum)
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(
        title = "PagoRequestDTO",
        description = "Datos para crear y procesar un nuevo pago",
        example = """
        {
          "pedidoId": 12345,
          "monto": 500000.00,
          "metodoPago": "TARJETA_CREDITO"
        }
        """
)
public class PagoRequestDTO {

    @NotNull(message = "El ID del pedido es obligatorio")
    @Schema(
            description = "Identificador único del pedido asociado a este pago",
            example = "12345",
            requiredMode = Schema.RequiredMode.REQUIRED
    )
    private Long pedidoId;

    @NotNull(message = "El monto es obligatorio")
    @DecimalMin(value = "0.0", inclusive = false, message = "El monto debe ser mayor a 0")
    @Schema(
            description = "Monto del pago en CLP (Pesos Chilenos). Debe ser mayor a 0 y no exceder 1,000,000",
            example = "500000.00",
            requiredMode = Schema.RequiredMode.REQUIRED,
            minimum = "0.01",
            maximum = "1000000.00"
    )
    private BigDecimal monto;

    @NotNull(message = "El método de pago es obligatorio")
    @Schema(
            description = "Método de pago utilizado. Valores permitidos: TARJETA_CREDITO, TARJETA_DEBITO, TRANSFERENCIA, PAYPAL",
            example = "TARJETA_CREDITO",
            requiredMode = Schema.RequiredMode.REQUIRED,
            allowableValues = {"TARJETA_CREDITO", "TARJETA_DEBITO", "TRANSFERENCIA", "PAYPAL"}
    )
    private String metodoPago;
}