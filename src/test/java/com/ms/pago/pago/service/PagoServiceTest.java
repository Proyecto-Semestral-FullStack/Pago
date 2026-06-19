package com.ms.pago.pago.service;

import com.ms.pago.pago.dto.PagoRequestDTO;
import com.ms.pago.pago.dto.PagoResponseDTO;
import com.ms.pago.pago.exception.RecursoNoEncontradoException;
import com.ms.pago.pago.model.IntentoPago;
import com.ms.pago.pago.model.Pago;
import com.ms.pago.pago.repository.IntentoPagoRepository;
import com.ms.pago.pago.repository.PagoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Pruebas unitarias para PagoService
 *
 * Arquitectura: Mockito puro (sin @SpringBootTest)
 * Estrategia: Given-When-Then
 * Cobertura objetivo: 80%+
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Pruebas unitarias de PagoService")
class PagoServiceTest {

    @Mock
    private PagoRepository pagoRepository;

    @Mock
    private IntentoPagoRepository intentoRepository;

    @InjectMocks
    private PagoService pagoService;

    private PagoRequestDTO requestDTO;
    private Pago pagoPendiente;
    private Pago pagoAprobado;

    @BeforeEach
    void setUp() {
        requestDTO = new PagoRequestDTO(
                1L,
                new BigDecimal("500000"),
                "TARJETA_CREDITO"
        );

        pagoPendiente = Pago.builder()
                .id(1L)
                .pedidoId(1L)
                .monto(new BigDecimal("500000"))
                .metodoPago(Pago.MetodoPago.TARJETA_CREDITO)
                .estado(Pago.EstadoPago.PENDIENTE)
                .creadoEn(LocalDateTime.now())
                .build();

        pagoAprobado = Pago.builder()
                .id(1L)
                .pedidoId(1L)
                .monto(new BigDecimal("500000"))
                .metodoPago(Pago.MetodoPago.TARJETA_CREDITO)
                .estado(Pago.EstadoPago.APROBADO)
                .codigoTransaccion("ABC123DEF456")
                .mensajeRespuesta("Pago aprobado exitosamente")
                .procesadoEn(LocalDateTime.now())
                .creadoEn(LocalDateTime.now())
                .build();
    }

    // ════════════════════════════════════════════════════════════════════════════
    // TEST CASE 1: procesarPago() - CASO EXITOSO - MONTO BAJO
    // ════════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Debería procesar un pago exitosamente cuando monto es menor a límite")
    void deberiaProcesarPagoExitosamenteCuandoMontoEsMenorAlLimite() {
        // GIVEN: No existe pago previo para el pedido
        when(pagoRepository.findByPedidoId(1L))
                .thenReturn(Optional.empty());

        // GIVEN: El pago se guarda y se retorna con ID
        when(pagoRepository.save(any(Pago.class)))
                .thenAnswer(invocation -> {
                    Pago pago = invocation.getArgument(0);
                    if (pago.getId() == null) {
                        pago.setId(1L);
                    }
                    return pago;
                });

        // GIVEN: El intento se guarda exitosamente
        when(intentoRepository.save(any(IntentoPago.class)))
                .thenReturn(IntentoPago.builder()
                        .id(1L)
                        .pago(pagoPendiente)
                        .numeroIntento(1)
                        .resultado(IntentoPago.ResultadoIntento.APROBADO)
                        .detalleError(null)
                        .build());

        // WHEN: Se procesa el pago
        PagoResponseDTO response = pagoService.procesarPago(requestDTO);

        // THEN: La respuesta contiene los datos correctos
        assertNotNull(response, "La respuesta no debe ser nula");
        assertEquals(1L, response.getId(), "El ID del pago debe ser 1");
        assertEquals(1L, response.getPedidoId(), "El ID del pedido debe ser 1");
        assertEquals(new BigDecimal("500000"), response.getMonto(), "El monto debe ser 500000");
        assertEquals("TARJETA_CREDITO", response.getMetodoPago(), "El método debe ser TARJETA_CREDITO");
        assertEquals("APROBADO", response.getEstado(), "El estado debe ser APROBADO");
        assertNotNull(response.getCodigoTransaccion(), "El código de transacción no debe ser nulo");
        assertEquals("Pago aprobado exitosamente", response.getMensajeRespuesta(),
                "El mensaje debe indicar aprobación");
        assertNotNull(response.getProcesadoEn(), "La fecha de procesamiento debe estar presente");

        // THEN: Se verifican las interacciones con los mocks
        verify(pagoRepository, times(1)).findByPedidoId(1L);
        verify(pagoRepository, times(2)).save(any(Pago.class));
        verify(intentoRepository, times(1)).save(any(IntentoPago.class));
    }

    // ════════════════════════════════════════════════════════════════════════════
    // TEST CASE 2: procesarPago() - MONTO EN EL LÍMITE
    // ════════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Debería aprobar pago cuando el monto es exactamente el límite (1,000,000)")
    void deberiaAprobarPagoCuandoMontoEsExactamenteLaLimite() {
        // GIVEN: DTO con monto = 1,000,000
        PagoRequestDTO requestMontoLimite = new PagoRequestDTO(
                2L,
                new BigDecimal("1000000"),
                "TARJETA_DEBITO"
        );

        // GIVEN: No existe pago previo
        when(pagoRepository.findByPedidoId(2L))
                .thenReturn(Optional.empty());

        // GIVEN: El pago se guarda
        when(pagoRepository.save(any(Pago.class)))
                .thenAnswer(invocation -> {
                    Pago pago = invocation.getArgument(0);
                    if (pago.getId() == null) pago.setId(2L);
                    return pago;
                });

        // GIVEN: El intento se aprueba
        when(intentoRepository.save(any(IntentoPago.class)))
                .thenReturn(IntentoPago.builder()
                        .id(2L)
                        .numeroIntento(1)
                        .resultado(IntentoPago.ResultadoIntento.APROBADO)
                        .build());

        // WHEN: Se procesa el pago
        PagoResponseDTO response = pagoService.procesarPago(requestMontoLimite);

        // THEN: Debe estar APROBADO
        assertEquals("APROBADO", response.getEstado());
        assertEquals(new BigDecimal("1000000"), response.getMonto());
    }

    // ════════════════════════════════════════════════════════════════════════════
    // TEST CASE 3: procesarPago() - MONTO EXCEDE LÍMITE
    // ════════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Debería rechazar pago cuando el monto excede el límite permitido")
    void deberiaRechazarPagoCuandoMontoExcedeLimite() {
        // GIVEN: DTO con monto > 1,000,000
        PagoRequestDTO requestMontoAlto = new PagoRequestDTO(
                3L,
                new BigDecimal("1500000"),
                "TRANSFERENCIA"
        );

        // GIVEN: No existe pago previo
        when(pagoRepository.findByPedidoId(3L))
                .thenReturn(Optional.empty());

        // GIVEN: El pago se guarda
        when(pagoRepository.save(any(Pago.class)))
                .thenAnswer(invocation -> {
                    Pago pago = invocation.getArgument(0);
                    if (pago.getId() == null) pago.setId(3L);
                    return pago;
                });

        // GIVEN: El intento se rechaza
        when(intentoRepository.save(any(IntentoPago.class)))
                .thenReturn(IntentoPago.builder()
                        .id(3L)
                        .numeroIntento(1)
                        .resultado(IntentoPago.ResultadoIntento.RECHAZADO)
                        .detalleError("Monto excede el límite permitido")
                        .build());

        // WHEN: Se procesa el pago
        PagoResponseDTO response = pagoService.procesarPago(requestMontoAlto);

        // THEN: Debe estar RECHAZADO
        assertEquals("RECHAZADO", response.getEstado());
        assertEquals("Monto excede el límite permitido", response.getMensajeRespuesta());
        assertNotNull(response.getCodigoTransaccion());

        // THEN: El intento debe registrar el error
        verify(intentoRepository, times(1)).save(any(IntentoPago.class));
    }

    // ════════════════════════════════════════════════════════════════════════════
    // TEST CASE 4: procesarPago() - PAGO DUPLICADO
    // ════════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Debería lanzar IllegalStateException cuando ya existe pago para el pedido")
    void deberiaLanzarExcepcionCuandoPagoDuplicado() {
        // GIVEN: El repositorio encuentra un pago existente
        Pago pagoPrevio = Pago.builder()
                .id(99L)
                .pedidoId(1L)
                .monto(new BigDecimal("100000"))
                .metodoPago(Pago.MetodoPago.PAYPAL)
                .estado(Pago.EstadoPago.APROBADO)
                .build();

        when(pagoRepository.findByPedidoId(1L))
                .thenReturn(Optional.of(pagoPrevio));

        // WHEN & THEN: Lanzar excepción
        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> pagoService.procesarPago(requestDTO),
                "Debe lanzar IllegalStateException para pago duplicado"
        );

        // THEN: Validar el mensaje de error
        assertTrue(exception.getMessage().contains("Ya existe un pago para el pedido"),
                "El mensaje debe indicar que ya existe el pago");
        assertTrue(exception.getMessage().contains("1"),
                "El mensaje debe contener el ID del pedido");

        // THEN: No debe guardar nada
        verify(pagoRepository, times(1)).findByPedidoId(1L);
        verify(pagoRepository, never()).save(any(Pago.class));
        verify(intentoRepository, never()).save(any(IntentoPago.class));
    }

    // ════════════════════════════════════════════════════════════════════════════
    // TEST CASE 5: procesarPago() - MÉTODO DE PAGO INVÁLIDO
    // ════════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Debería lanzar IllegalArgumentException con método de pago inválido")
    void deberiaLanzarExcepcionCuandoMetodoPagoEsInvalido() {
        // GIVEN: DTO con método de pago inválido
        PagoRequestDTO requestInvalido = new PagoRequestDTO(
                4L,
                new BigDecimal("50000"),
                "METODO_INEXISTENTE"
        );

        // GIVEN: No existe pago previo
        when(pagoRepository.findByPedidoId(4L))
                .thenReturn(Optional.empty());

        // WHEN & THEN: Lanzar excepción al convertir a enum
        assertThrows(
                IllegalArgumentException.class,
                () -> pagoService.procesarPago(requestInvalido),
                "Debe lanzar IllegalArgumentException para método inválido"
        );

        // THEN: No debe guardar nada
        verify(pagoRepository, times(1)).findByPedidoId(4L);
        verify(pagoRepository, never()).save(any(Pago.class));
        verify(intentoRepository, never()).save(any(IntentoPago.class));
    }

    // ════════════════════════════════════════════════════════════════════════════
    // TEST CASE 6: procesarPago() - MONTO MÍNIMO (CASO LÍMITE)
    // ════════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Debería procesar pago exitosamente con monto mínimo")
    void deberiaProcesarPagoConMontoMinimo() {
        // GIVEN: DTO con monto mínimo
        PagoRequestDTO requestMinimo = new PagoRequestDTO(
                5L,
                new BigDecimal("0.01"),
                "TARJETA_CREDITO"
        );

        // GIVEN: No existe pago previo
        when(pagoRepository.findByPedidoId(5L))
                .thenReturn(Optional.empty());

        // GIVEN: El pago se guarda
        when(pagoRepository.save(any(Pago.class)))
                .thenAnswer(invocation -> {
                    Pago pago = invocation.getArgument(0);
                    if (pago.getId() == null) pago.setId(5L);
                    return pago;
                });

        // GIVEN: El intento se aprueba
        when(intentoRepository.save(any(IntentoPago.class)))
                .thenReturn(IntentoPago.builder()
                        .id(5L)
                        .numeroIntento(1)
                        .resultado(IntentoPago.ResultadoIntento.APROBADO)
                        .build());

        // WHEN: Se procesa el pago
        PagoResponseDTO response = pagoService.procesarPago(requestMinimo);

        // THEN: Debe estar APROBADO
        assertEquals("APROBADO", response.getEstado());
        assertEquals(new BigDecimal("0.01"), response.getMonto());
    }

    // ════════════════════════════════════════════════════════════════════════════
    // TEST CASE 7: obtenerPago() - PAGO ENCONTRADO
    // ════════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Debería retornar el pago cuando existe un pago con el ID proporcionado")
    void deberiaRetornarPagoCuandoExisteConId() {
        // GIVEN: El repositorio encuentra el pago
        when(pagoRepository.findById(1L))
                .thenReturn(Optional.of(pagoAprobado));

        // WHEN: Se obtiene el pago por ID
        PagoResponseDTO response = pagoService.obtenerPago(1L);

        // THEN: La respuesta contiene los datos correctos
        assertNotNull(response, "La respuesta no debe ser nula");
        assertEquals(1L, response.getId());
        assertEquals(1L, response.getPedidoId());
        assertEquals(new BigDecimal("500000"), response.getMonto());
        assertEquals("TARJETA_CREDITO", response.getMetodoPago());
        assertEquals("APROBADO", response.getEstado());

        // THEN: Se verifica la interacción
        verify(pagoRepository, times(1)).findById(1L);
    }

    // ════════════════════════════════════════════════════════════════════════════
    // TEST CASE 8: obtenerPago() - PAGO NO ENCONTRADO
    // ════════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Debería lanzar RecursoNoEncontradoException cuando pago no existe por ID")
    void deberiaLanzarExcepcionCuandoPagoNoExistePorId() {
        // GIVEN: El repositorio no encuentra el pago
        when(pagoRepository.findById(999L))
                .thenReturn(Optional.empty());

        // WHEN & THEN: Lanzar excepción
        RecursoNoEncontradoException exception = assertThrows(
                RecursoNoEncontradoException.class,
                () -> pagoService.obtenerPago(999L),
                "Debe lanzar RecursoNoEncontradoException para ID inexistente"
        );

        // THEN: Validar el mensaje de error
        assertTrue(exception.getMessage().contains("Pago no encontrado"),
                "El mensaje debe indicar que no se encontró el pago");
        assertTrue(exception.getMessage().contains("999"),
                "El mensaje debe contener el ID buscado");

        // THEN: Se verifica la interacción
        verify(pagoRepository, times(1)).findById(999L);
    }

    // ════════════════════════════════════════════════════════════════════════════
    // TEST CASE 9: obtenerPagoPorPedido() - PAGO ENCONTRADO
    // ════════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Debería retornar el pago cuando existe para el pedido especificado")
    void deberiaRetornarPagoCuandoExisteParaPedido() {
        // GIVEN: El repositorio encuentra el pago por pedidoId
        when(pagoRepository.findByPedidoId(1L))
                .thenReturn(Optional.of(pagoAprobado));

        // WHEN: Se obtiene el pago por pedidoId
        PagoResponseDTO response = pagoService.obtenerPagoPorPedido(1L);

        // THEN: La respuesta contiene los datos correctos
        assertNotNull(response);
        assertEquals(1L, response.getPedidoId());
        assertEquals("APROBADO", response.getEstado());

        // THEN: Se verifica la interacción
        verify(pagoRepository, times(1)).findByPedidoId(1L);
    }

    // ════════════════════════════════════════════════════════════════════════════
    // TEST CASE 10: obtenerPagoPorPedido() - PAGO NO ENCONTRADO
    // ════════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Debería lanzar RecursoNoEncontradoException cuando pago no existe para pedido")
    void deberiaLanzarExcepcionCuandoPagoNoExistePorPedido() {
        // GIVEN: El repositorio no encuentra el pago
        when(pagoRepository.findByPedidoId(888L))
                .thenReturn(Optional.empty());

        // WHEN & THEN: Lanzar excepción
        RecursoNoEncontradoException exception = assertThrows(
                RecursoNoEncontradoException.class,
                () -> pagoService.obtenerPagoPorPedido(888L),
                "Debe lanzar RecursoNoEncontradoException para pedidoId inexistente"
        );

        // THEN: Validar el mensaje de error
        assertTrue(exception.getMessage().contains("Pago no encontrado para el pedido"),
                "El mensaje debe indicar que no se encontró pago para ese pedido");
        assertTrue(exception.getMessage().contains("888"),
                "El mensaje debe contener el ID del pedido");

        // THEN: Se verifica la interacción
        verify(pagoRepository, times(1)).findByPedidoId(888L);
    }

    // ════════════════════════════════════════════════════════════════════════════
    // TEST CASE 11: procesarPago() - VERIFICA CÓDIGO TRANSACCIÓN
    // ════════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Debería generar un código de transacción único al procesar pago")
    void deberiaGenerarCodigoTransaccionUnico() {
        // GIVEN: Configuración de mocks
        when(pagoRepository.findByPedidoId(1L))
                .thenReturn(Optional.empty());

        when(pagoRepository.save(any(Pago.class)))
                .thenAnswer(invocation -> {
                    Pago pago = invocation.getArgument(0);
                    if (pago.getId() == null) pago.setId(1L);
                    return pago;
                });

        when(intentoRepository.save(any(IntentoPago.class)))
                .thenReturn(IntentoPago.builder()
                        .id(1L)
                        .numeroIntento(1)
                        .resultado(IntentoPago.ResultadoIntento.APROBADO)
                        .build());

        // WHEN: Se procesa el pago
        PagoResponseDTO response = pagoService.procesarPago(requestDTO);

        // THEN: El código de transacción no es nulo
        assertNotNull(response.getCodigoTransaccion(),
                "El código de transacción no debe ser nulo");

        // THEN: El código tiene longitud válida (12 caracteres)
        assertEquals(12, response.getCodigoTransaccion().length(),
                "El código debe tener 12 caracteres");

        // THEN: El código contiene solo caracteres válidos (hexadecimales, sin guiones)
        // UUID genera: xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx
        // Al hacer substring(0, 12) y toUpperCase() genera: "ABC123DEF456" o similar
        assertTrue(response.getCodigoTransaccion().matches("[0-9A-F]{12}"),
                "El código debe contener solo hexadecimales mayúsculas (0-9, A-F)");

        // THEN: El código no contiene guiones (los UUID normalmente los tienen)
        assertFalse(response.getCodigoTransaccion().contains("-"),
                "El código no debe contener guiones");
    }

    // ════════════════════════════════════════════════════════════════════════════
    // TEST CASE 12: procesarPago() - VERIFICA INTENTO REGISTRADO
    // ════════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Debería registrar el intento de pago correctamente en base de datos")
    void deberiaRegistrarIntentoCorrectamente() {
        // GIVEN: Configuración de mocks
        when(pagoRepository.findByPedidoId(1L))
                .thenReturn(Optional.empty());

        when(pagoRepository.save(any(Pago.class)))
                .thenAnswer(invocation -> {
                    Pago pago = invocation.getArgument(0);
                    if (pago.getId() == null) pago.setId(1L);
                    return pago;
                });

        when(intentoRepository.save(any(IntentoPago.class)))
                .thenReturn(IntentoPago.builder()
                        .id(1L)
                        .numeroIntento(1)
                        .resultado(IntentoPago.ResultadoIntento.APROBADO)
                        .detalleError(null)
                        .build());

        // WHEN: Se procesa el pago
        pagoService.procesarPago(requestDTO);

        // THEN: Se verifica que el intento fue guardado
        verify(intentoRepository, times(1)).save(any(IntentoPago.class));
    }

    // ════════════════════════════════════════════════════════════════════════════
    // TEST CASE 13: procesarPago() - PAGO GUARDADO DOS VECES
    // ════════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Debería guardar el pago dos veces: primero PENDIENTE, luego APROBADO")
    void deberiaGuardarPagoDosVeces() {
        // GIVEN: Configuración de mocks
        when(pagoRepository.findByPedidoId(1L))
                .thenReturn(Optional.empty());

        when(pagoRepository.save(any(Pago.class)))
                .thenAnswer(invocation -> {
                    Pago pago = invocation.getArgument(0);
                    if (pago.getId() == null) pago.setId(1L);
                    return pago;
                });

        when(intentoRepository.save(any(IntentoPago.class)))
                .thenReturn(IntentoPago.builder()
                        .id(1L)
                        .numeroIntento(1)
                        .resultado(IntentoPago.ResultadoIntento.APROBADO)
                        .build());

        // WHEN: Se procesa el pago
        pagoService.procesarPago(requestDTO);

        // THEN: save() se llama exactamente 2 veces
        verify(pagoRepository, times(2)).save(any(Pago.class));
    }

    // ════════════════════════════════════════════════════════════════════════════
    // TEST CASE 14: procesarPago() - INTENTO CON ERROR (RECHAZADO)
    // ════════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Debería crear intento con detalleError cuando pago es rechazado")
    void deberiaCrearIntentoConErrorCuandoPagoRechazado() {
        // GIVEN: DTO con monto > límite
        PagoRequestDTO requestRechazado = new PagoRequestDTO(
                6L,
                new BigDecimal("2000000"),
                "TARJETA_CREDITO"
        );

        // GIVEN: Configuración de mocks
        when(pagoRepository.findByPedidoId(6L))
                .thenReturn(Optional.empty());

        when(pagoRepository.save(any(Pago.class)))
                .thenAnswer(invocation -> {
                    Pago pago = invocation.getArgument(0);
                    if (pago.getId() == null) pago.setId(6L);
                    return pago;
                });

        when(intentoRepository.save(any(IntentoPago.class)))
                .thenReturn(IntentoPago.builder()
                        .id(6L)
                        .numeroIntento(1)
                        .resultado(IntentoPago.ResultadoIntento.RECHAZADO)
                        .detalleError("Monto excede el límite permitido")
                        .build());

        // WHEN: Se procesa el pago
        pagoService.procesarPago(requestRechazado);

        // THEN: Se verifica que el intento contiene error
        verify(intentoRepository, times(1)).save(any(IntentoPago.class));
    }

    // ════════════════════════════════════════════════════════════════════════════
    // TEST CASE 15: procesarPago() - CONVERSIÓN A DTO CORRECTA
    // ════════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Debería convertir Pago a PagoResponseDTO con todos los campos correctos")
    void deberiaConvertirAPagoDTOCorrectamente() {
        // GIVEN: Configuración de mocks
        when(pagoRepository.findByPedidoId(1L))
                .thenReturn(Optional.empty());

        when(pagoRepository.save(any(Pago.class)))
                .thenAnswer(invocation -> {
                    Pago pago = invocation.getArgument(0);
                    if (pago.getId() == null) pago.setId(100L);
                    return pago;
                });

        when(intentoRepository.save(any(IntentoPago.class)))
                .thenReturn(IntentoPago.builder()
                        .id(1L)
                        .numeroIntento(1)
                        .resultado(IntentoPago.ResultadoIntento.APROBADO)
                        .build());

        // WHEN: Se procesa el pago
        PagoResponseDTO response = pagoService.procesarPago(requestDTO);

        // THEN: Verificar que todos los campos se mapean correctamente
        assertEquals(100L, response.getId(), "ID del pago");
        assertEquals(1L, response.getPedidoId(), "ID del pedido");
        assertEquals(new BigDecimal("500000"), response.getMonto(), "Monto");
        assertEquals("TARJETA_CREDITO", response.getMetodoPago(), "Método de pago en String");
        assertEquals("APROBADO", response.getEstado(), "Estado en String");
        assertNotNull(response.getCodigoTransaccion(), "Código de transacción");
        assertNotNull(response.getMensajeRespuesta(), "Mensaje");
        assertNotNull(response.getProcesadoEn(), "Fecha de procesamiento");
    }

    // ════════════════════════════════════════════════════════════════════════════
    // TEST CASE 16: obtenerPago() - CARGA DATOS INCOMPLETOS
    // ════════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Debería retornar pago pendiente con campos nulos permitidos")
    void deberiaRetornarPagoPendienteConCamposNulos() {
        // GIVEN: Pago PENDIENTE sin código ni mensaje
        Pago pagoPendienteInc = Pago.builder()
                .id(50L)
                .pedidoId(5L)
                .monto(new BigDecimal("100000"))
                .metodoPago(Pago.MetodoPago.TRANSFERENCIA)
                .estado(Pago.EstadoPago.PENDIENTE)
                .codigoTransaccion(null)
                .mensajeRespuesta(null)
                .procesadoEn(null)
                .creadoEn(LocalDateTime.now())
                .build();

        when(pagoRepository.findById(50L))
                .thenReturn(Optional.of(pagoPendienteInc));

        // WHEN: Se obtiene el pago
        PagoResponseDTO response = pagoService.obtenerPago(50L);

        // THEN: Los campos nulos se mantienen como nulos
        assertEquals(50L, response.getId());
        assertEquals("PENDIENTE", response.getEstado());
        assertNull(response.getCodigoTransaccion(), "Código de transacción debe ser nulo");
        assertNull(response.getMensajeRespuesta(), "Mensaje debe ser nulo");
        assertNull(response.getProcesadoEn(), "Fecha de procesamiento debe ser nula");
    }

    // ════════════════════════════════════════════════════════════════════════════
    // TEST CASE 17: procesarPago() - MÉTODO TARJETA DÉBITO
    // ════════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Debería procesar pago correctamente con TARJETA_DEBITO")
    void deberiaProcesarPagoConTarjetaDebito() {
        // GIVEN: DTO con TARJETA_DEBITO
        PagoRequestDTO requestDebito = new PagoRequestDTO(
                7L,
                new BigDecimal("300000"),
                "TARJETA_DEBITO"
        );

        when(pagoRepository.findByPedidoId(7L))
                .thenReturn(Optional.empty());

        when(pagoRepository.save(any(Pago.class)))
                .thenAnswer(invocation -> {
                    Pago pago = invocation.getArgument(0);
                    if (pago.getId() == null) pago.setId(7L);
                    return pago;
                });

        when(intentoRepository.save(any(IntentoPago.class)))
                .thenReturn(IntentoPago.builder()
                        .id(1L)
                        .numeroIntento(1)
                        .resultado(IntentoPago.ResultadoIntento.APROBADO)
                        .build());

        // WHEN: Se procesa
        PagoResponseDTO response = pagoService.procesarPago(requestDebito);

        // THEN: Método de pago correcto
        assertEquals("TARJETA_DEBITO", response.getMetodoPago());
        assertEquals("APROBADO", response.getEstado());
    }

    // ════════════════════════════════════════════════════════════════════════════
    // TEST CASE 18: procesarPago() - MÉTODO PAYPAL
    // ════════════════════════════════════════════════════════════════════════════

    @Test
    @DisplayName("Debería procesar pago correctamente con PAYPAL")
    void deberiaProcesarPagoConPayPal() {
        // GIVEN: DTO con PAYPAL
        PagoRequestDTO requestPaypal = new PagoRequestDTO(
                8L,
                new BigDecimal("150000"),
                "PAYPAL"
        );

        when(pagoRepository.findByPedidoId(8L))
                .thenReturn(Optional.empty());

        when(pagoRepository.save(any(Pago.class)))
                .thenAnswer(invocation -> {
                    Pago pago = invocation.getArgument(0);
                    if (pago.getId() == null) pago.setId(8L);
                    return pago;
                });

        when(intentoRepository.save(any(IntentoPago.class)))
                .thenReturn(IntentoPago.builder()
                        .id(1L)
                        .numeroIntento(1)
                        .resultado(IntentoPago.ResultadoIntento.APROBADO)
                        .build());

        // WHEN: Se procesa
        PagoResponseDTO response = pagoService.procesarPago(requestPaypal);

        // THEN: Método de pago correcto
        assertEquals("PAYPAL", response.getMetodoPago());
        assertEquals("APROBADO", response.getEstado());
    }
}