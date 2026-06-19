package com.ms.pago.pago.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.ms.pago.pago.dto.PagoRequestDTO;
import com.ms.pago.pago.dto.PagoResponseDTO;
import com.ms.pago.pago.exception.ErrorResponse;
import com.ms.pago.pago.service.PagoService;

/**
 * Controlador REST para gestión de pagos.
 *
 * Proporciona endpoints para procesar, consultar y gestionar pagos
 * en el microservicio de pagos de FrikiTienda.
 *
 * Rutas base: /api/pagos
 *
 * Endpoints disponibles:
 * - POST   /api/pagos                  → Crear y procesar nuevo pago
 * - GET    /api/pagos/{id}             → Obtener pago por ID
 * - GET    /api/pagos/pedido/{pedidoId} → Obtener pago por ID de pedido
 */
@RestController
@RequestMapping("/api/pagos")
@RequiredArgsConstructor
@Tag(
        name = "Gestión de Pagos",
        description = """
        API REST para procesar y consultar pagos de pedidos en FrikiTienda.
        
        Funcionalidades principales:
        - Procesamiento de pagos con validaciones de monto
        - Consulta de pagos por ID o por ID de pedido
        - Generación automática de código de transacción
        - Registro de intentos de pago para auditoría
        - Manejo de excepciones consistente
        
        Reglas de negocio:
        - No puede haber dos pagos para el mismo pedido
        - Montos > 1,000,000 CLP se rechazan automáticamente
        - Cada pago genera un código de transacción único
        - Todos los pasos se registran para auditoría
        
        Métodos de pago soportados:
        - TARJETA_CREDITO
        - TARJETA_DEBITO
        - TRANSFERENCIA
        - PAYPAL
        """
)
public class PagoController {

    private final PagoService pagoService;

    /**
     * ════════════════════════════════════════════════════════════════════════════
     * ENDPOINT 1: POST /api/pagos
     *
     * Procesa un nuevo pago para un pedido
     * ════════════════════════════════════════════════════════════════════════════
     */
    @PostMapping
    @Operation(
            summary = "Procesar un nuevo pago",
            description = """
            Crea y procesa un nuevo pago para un pedido.
            
            El pago se crea inicialmente en estado PENDIENTE, luego se aplican
            las reglas de negocio para determinar si será APROBADO o RECHAZADO.
            
            Regla de aprobación automática:
            - Si monto ≤ 1,000,000 CLP → APROBADO
            - Si monto > 1,000,000 CLP → RECHAZADO
            
            Pasos del procesamiento:
            1. Validar que el pedido no tenga pago previo (si existe → 409 Conflict)
            2. Crear pago en estado PENDIENTE
            3. Aplicar regla de límite de monto
            4. Generar código de transacción único (12 caracteres)
            5. Registrar intento en tabla de auditoría
            6. Actualizar estado del pago con resultado
            7. Retornar pago procesado (201 Created)
            
            Validaciones del DTO:
            - pedidoId: obligatorio, Long
            - monto: obligatorio, > 0, ≤ 1,000,000
            - metodoPago: obligatorio, debe ser enum válido
            
            Tiempo estimado de respuesta: < 100ms
            """,
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "Datos para procesar el pago",
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = PagoRequestDTO.class),
                            examples = {
                                    @ExampleObject(
                                            name = "Pago con monto aprobable",
                                            summary = "Monto menor a 1,000,000 → será APROBADO",
                                            value = """
                            {
                              "pedidoId": 12345,
                              "monto": 500000.00,
                              "metodoPago": "TARJETA_CREDITO"
                            }
                            """
                                    ),
                                    @ExampleObject(
                                            name = "Pago con monto alto",
                                            summary = "Monto mayor a 1,000,000 → será RECHAZADO",
                                            value = """
                            {
                              "pedidoId": 67890,
                              "monto": 1500000.00,
                              "metodoPago": "TRANSFERENCIA"
                            }
                            """
                                    ),
                                    @ExampleObject(
                                            name = "Pago con PAYPAL",
                                            summary = "Ejemplo con method PAYPAL",
                                            value = """
                            {
                              "pedidoId": 11111,
                              "monto": 250000.00,
                              "metodoPago": "PAYPAL"
                            }
                            """
                                    )
                            }
                    )
            )
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Pago procesado exitosamente",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = PagoResponseDTO.class),
                            examples = {
                                    @ExampleObject(
                                            name = "Respuesta - Pago Aprobado",
                                            summary = "Pago con monto aprobable",
                                            value = """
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
                                    ),
                                    @ExampleObject(
                                            name = "Respuesta - Pago Rechazado",
                                            summary = "Pago con monto que excede límite",
                                            value = """
                            {
                              "id": 2,
                              "pedidoId": 67890,
                              "monto": 1500000.00,
                              "metodoPago": "TRANSFERENCIA",
                              "estado": "RECHAZADO",
                              "codigoTransaccion": "REJ789GHI012",
                              "mensajeRespuesta": "Monto excede el límite permitido",
                              "procesadoEn": "2025-06-19T15:31:05"
                            }
                            """
                                    )
                            }
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Error de validación en los datos de entrada",
                    content = @Content(
                            mediaType = "application/json",
                            examples = {
                                    @ExampleObject(
                                            name = "Error - pedidoId null",
                                            summary = "El pedidoId es obligatorio",
                                            value = """
                            {
                              "pedidoId": "El ID del pedido es obligatorio"
                            }
                            """
                                    ),
                                    @ExampleObject(
                                            name = "Error - monto inválido",
                                            summary = "El monto debe ser mayor a 0",
                                            value = """
                            {
                              "monto": "El monto debe ser mayor a 0"
                            }
                            """
                                    ),
                                    @ExampleObject(
                                            name = "Error - método de pago inválido",
                                            summary = "Método de pago no reconocido",
                                            value = """
                            {
                              "error": "Método de pago inválido: CRIPTO"
                            }
                            """
                                    )
                            }
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Conflicto: Ya existe un pago para este pedido",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class),
                            examples = @ExampleObject(
                                    name = "Error - Pago Duplicado",
                                    summary = "Intento de crear pago para pedido que ya tiene pago",
                                    value = """
                        {
                          "status": 409,
                          "mensaje": "Ya existe un pago para el pedido 12345",
                          "timestamp": "2025-06-19T15:30:45"
                        }
                        """
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Error interno del servidor",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class),
                            examples = @ExampleObject(
                                    value = """
                        {
                          "status": 500,
                          "mensaje": "Error interno del servidor: ...",
                          "timestamp": "2025-06-19T15:30:45"
                        }
                        """
                            )
                    )
            )
    })
    public ResponseEntity<PagoResponseDTO> procesarPago(
            @Valid @RequestBody PagoRequestDTO dto) {
        PagoResponseDTO response = pagoService.procesarPago(dto);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * ════════════════════════════════════════════════════════════════════════════
     * ENDPOINT 2: GET /api/pagos/{id}
     *
     * Obtiene un pago específico por su ID primario
     * ════════════════════════════════════════════════════════════════════════════
     */
    @GetMapping("/{id}")
    @Operation(
            summary = "Obtener pago por ID",
            description = """
            Consulta los detalles completos de un pago específico utilizando
            su identificador único (ID primario de la tabla pago).
            
            Casos de uso:
            - Verificar estado de un pago conocido
            - Obtener código de transacción para rastreo
            - Consultar detalles completos de procesamiento
            
            Este endpoint retorna el pago tal como está almacenado en la BD,
            incluyendo timestamp de creación y procesamiento.
            
            Nota: Si necesitas buscar por ID de pedido, usa GET /api/pagos/pedido/{pedidoId}
            
            Tiempo estimado de respuesta: < 50ms
            """,
            parameters = @Parameter(
                    name = "id",
                    description = "Identificador único del pago (ID primario)",
                    example = "1",
                    required = true,
                    schema = @Schema(type = "integer", format = "int64")
            )
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Pago encontrado y retornado exitosamente",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = PagoResponseDTO.class),
                            examples = @ExampleObject(
                                    name = "Respuesta - Pago Encontrado",
                                    summary = "Detalles completos del pago",
                                    value = """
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
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Pago no encontrado con el ID proporcionado",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class),
                            examples = @ExampleObject(
                                    name = "Error - Pago No Encontrado",
                                    summary = "El ID no existe en la BD",
                                    value = """
                        {
                          "status": 404,
                          "mensaje": "Pago no encontrado con ID: 999",
                          "timestamp": "2025-06-19T15:30:45"
                        }
                        """
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Error interno del servidor",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class)
                    )
            )
    })
    public ResponseEntity<PagoResponseDTO> obtenerPago(
            @PathVariable
            @Parameter(
                    description = "ID del pago a consultar",
                    example = "1"
            )
            Long id) {
        return ResponseEntity.ok(pagoService.obtenerPago(id));
    }

    /**
     * ════════════════════════════════════════════════════════════════════════════
     * ENDPOINT 3: GET /api/pagos/pedido/{pedidoId}
     *
     * Obtiene el pago asociado a un ID de pedido específico
     * ════════════════════════════════════════════════════════════════════════════
     */
    @GetMapping("/pedido/{pedidoId}")
    @Operation(
            summary = "Obtener pago por ID de pedido",
            description = """
            Consulta el pago asociado a un pedido específico.
            
            Dado que la regla de negocio establece que cada pedido puede tener
            como máximo UN pago, este endpoint retorna exactamente un pago.
            
            Casos de uso:
            - Verificar si existe pago para un pedido
            - Obtener detalles de transacción conociendo solo el pedido
            - Consultar estado de pago en proceso de compra
            
            IMPORTANTE: Usa este endpoint cuando tienes el ID del pedido.
            Si tienes el ID del pago, usa GET /api/pagos/{id} en su lugar.
            
            Por qué separaremos endpoints:
            - Distinguir entre búsqueda por PK (pago.id) vs FK (pago.pedido_id)
            - Optimizar índices a nivel de BD
            - Claridad en propósito del endpoint
            
            Tiempo estimado de respuesta: < 50ms
            """,
            parameters = @Parameter(
                    name = "pedidoId",
                    description = "Identificador del pedido cuyo pago se desea consultar",
                    example = "12345",
                    required = true,
                    schema = @Schema(type = "integer", format = "int64")
            )
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Pago encontrado para el pedido",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = PagoResponseDTO.class),
                            examples = @ExampleObject(
                                    name = "Respuesta - Pago del Pedido",
                                    summary = "Detalles del pago asociado al pedido",
                                    value = """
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
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "No existe pago para el pedido especificado",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class),
                            examples = @ExampleObject(
                                    name = "Error - Sin Pago para Pedido",
                                    summary = "El pedido no tiene pago asociado",
                                    value = """
                        {
                          "status": 404,
                          "mensaje": "Pago no encontrado para el pedido: 99999",
                          "timestamp": "2025-06-19T15:30:45"
                        }
                        """
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Error interno del servidor",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ErrorResponse.class)
                    )
            )
    })
    public ResponseEntity<PagoResponseDTO> obtenerPagoPorPedido(
            @PathVariable
            @Parameter(
                    description = "ID del pedido para el cual obtener el pago",
                    example = "12345"
            )
            Long pedidoId) {
        return ResponseEntity.ok(pagoService.obtenerPagoPorPedido(pedidoId));
    }
}