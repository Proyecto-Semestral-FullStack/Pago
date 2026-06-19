package com.ms.pago.pago.exception;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Modelo genérico para respuestas de error en la API.
 *
 * Se utiliza para todas las respuestas de error HTTP (4xx, 5xx) y proporciona
 * información consistente sobre qué falló, cuándo y con qué código HTTP.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(
        title = "ErrorResponse",
        description = "Estructura estándar para respuestas de error de la API",
        example = """
        {
          "status": 404,
          "mensaje": "Pago no encontrado con ID: 999",
          "timestamp": "2025-06-19T15:30:45"
        }
        """
)
public class ErrorResponse {

    @Schema(
            description = "Código de estado HTTP del error",
            example = "404",
            requiredMode = Schema.RequiredMode.REQUIRED
    )
    private int status;

    @Schema(
            description = "Mensaje descriptivo del error en español",
            example = "Pago no encontrado con ID: 999",
            requiredMode = Schema.RequiredMode.REQUIRED
    )
    private String mensaje;

    @Schema(
            description = "Timestamp cuando ocurrió el error (en UTC)",
            example = "2025-06-19T15:30:45",
            requiredMode = Schema.RequiredMode.REQUIRED
    )
    private LocalDateTime timestamp;

}
