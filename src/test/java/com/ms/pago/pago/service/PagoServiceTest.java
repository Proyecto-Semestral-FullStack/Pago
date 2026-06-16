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

    // ==================== MOCKS ====================
    @Mock
    private PagoRepository pagoRepository;

    @Mock
    private IntentoPagoRepository intentoRepository;

    // ==================== INYECCIÓN ====================
    @InjectMocks
    private PagoService pagoService;

    // ==================== DATOS DE PRUEBA ====================
    private PagoRequestDTO requestDTO;
    private Pago pagoPendiente;
    private Pago pagoAprobado;

    @BeforeEach
    void setUp() {
        // DTO para crear un pago
        requestDTO = new PagoRequestDTO(
                1L,                              // pedidoId
                new BigDecimal("500000"),        // monto (< 1,000,000)
                "TARJETA_CREDITO"               // metodoPago
        );

        // Modelo: Pago en estado PENDIENTE
        pagoPendiente = Pago.builder()
                .id(1L)
                .pedidoId(1L)
                .monto(new BigDecimal("500000"))
                .metodoPago(Pago.MetodoPago.TARJETA_CREDITO)
                .estado(Pago.EstadoPago.PENDIENTE)
                .creadoEn(LocalDateTime.now())
                .build();

        // Modelo: Pago APROBADO (después de procesamiento)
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

    // ╔══════════════════════════════════════════════════════════════════════════╗
    // ║            TEST CASE 1: procesarPago() - CASO EXITOSO                   ║
    // ║            Escenario: Monto menor a 1,000,000 → APROBADO                ║
    // ╚══════════════════════════════════════════════════════════════════════════╝

    @Test
    @DisplayName("Debería procesar un pago exitosamente cuando monto es menor a límite")
    void deberiaProcesarPagoExitosamenteCuandoMontoEsMenorAlLimite() {
        // GIVEN: No existe pago previo para el pedido
        when(pagoRepository.findByPedidoId(1L))
                .thenReturn(Optional.empty());

        // GIVEN: El pago se guarda con estado PENDIENTE
        when(pagoRepository.save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.PENDIENTE)))
                .thenReturn(pagoPendiente);

        // GIVEN: El intento se guarda exitosamente
        when(intentoRepository.save(any(IntentoPago.class)))
                .thenReturn(IntentoPago.builder()
                        .id(1L)
                        .pago(pagoPendiente)
                        .numeroIntento(1)
                        .resultado(IntentoPago.ResultadoIntento.APROBADO)
                        .detalleError(null)
                        .build());

        // GIVEN: El pago se actualiza con estado APROBADO
        when(pagoRepository.save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.APROBADO)))
                .thenReturn(pagoAprobado);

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

    // ╔══════════════════════════════════════════════════════════════════════════╗
    // ║         TEST CASE 2: procesarPago() - MONTO EN EL LÍMITE                ║
    // ║         Escenario: Monto = 1,000,000 (exacto) → APROBADO               ║
    // ╚══════════════════════════════════════════════════════════════════════════╝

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

        // GIVEN: El pago se crea en PENDIENTE
        Pago pagoLimite = Pago.builder()
                .id(2L)
                .pedidoId(2L)
                .monto(new BigDecimal("1000000"))
                .metodoPago(Pago.MetodoPago.TARJETA_DEBITO)
                .estado(Pago.EstadoPago.PENDIENTE)
                .build();

        when(pagoRepository.save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.PENDIENTE)))
                .thenReturn(pagoLimite);

        // GIVEN: El intento se aprueba
        when(intentoRepository.save(any(IntentoPago.class)))
                .thenReturn(IntentoPago.builder()
                        .id(1L)
                        .pago(pagoLimite)
                        .numeroIntento(1)
                        .resultado(IntentoPago.ResultadoIntento.APROBADO)
                        .build());

        // GIVEN: El pago se actualiza a APROBADO
        Pago pagoAproLim = Pago.builder()
                .id(2L)
                .pedidoId(2L)
                .monto(new BigDecimal("1000000"))
                .metodoPago(Pago.MetodoPago.TARJETA_DEBITO)
                .estado(Pago.EstadoPago.APROBADO)
                .codigoTransaccion("LIM123456789")
                .mensajeRespuesta("Pago aprobado exitosamente")
                .build();

        when(pagoRepository.save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.APROBADO)))
                .thenReturn(pagoAproLim);

        // WHEN: Se procesa el pago
        PagoResponseDTO response = pagoService.procesarPago(requestMontoLimite);

        // THEN: Debe estar APROBADO
        assertEquals("APROBADO", response.getEstado());
        assertEquals(new BigDecimal("1000000"), response.getMonto());
    }

    // ╔══════════════════════════════════════════════════════════════════════════╗
    // ║         TEST CASE 3: procesarPago() - MONTO EXCEDE LÍMITE               ║
    // ║         Escenario: Monto > 1,000,000 → RECHAZADO                        ║
    // ╚══════════════════════════════════════════════════════════════════════════╝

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

        // GIVEN: El pago se crea en PENDIENTE
        Pago pagoAlto = Pago.builder()
                .id(3L)
                .pedidoId(3L)
                .monto(new BigDecimal("1500000"))
                .metodoPago(Pago.MetodoPago.TRANSFERENCIA)
                .estado(Pago.EstadoPago.PENDIENTE)
                .build();

        when(pagoRepository.save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.PENDIENTE)))
                .thenReturn(pagoAlto);

        // GIVEN: El intento se rechaza
        when(intentoRepository.save(any(IntentoPago.class)))
                .thenReturn(IntentoPago.builder()
                        .id(1L)
                        .pago(pagoAlto)
                        .numeroIntento(1)
                        .resultado(IntentoPago.ResultadoIntento.RECHAZADO)
                        .detalleError("Monto excede el límite permitido")
                        .build());

        // GIVEN: El pago se actualiza a RECHAZADO
        Pago pagoRechazado = Pago.builder()
                .id(3L)
                .pedidoId(3L)
                .monto(new BigDecimal("1500000"))
                .metodoPago(Pago.MetodoPago.TRANSFERENCIA)
                .estado(Pago.EstadoPago.RECHAZADO)
                .codigoTransaccion("REJ123456789")
                .mensajeRespuesta("Monto excede el límite permitido")
                .build();

        when(pagoRepository.save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.RECHAZADO)))
                .thenReturn(pagoRechazado);

        // WHEN: Se procesa el pago
        PagoResponseDTO response = pagoService.procesarPago(requestMontoAlto);

        // THEN: Debe estar RECHAZADO
        assertEquals("RECHAZADO", response.getEstado());
        assertEquals("Monto excede el límite permitido", response.getMensajeRespuesta());
        assertNotNull(response.getCodigoTransaccion());

        // THEN: El intento debe registrar el error
        verify(intentoRepository, times(1)).save(argThat(intento ->
                intento.getResultado() == IntentoPago.ResultadoIntento.RECHAZADO
        ));
    }

    // ╔══════════════════════════════════════════════════════════════════════════╗
    // ║      TEST CASE 4: procesarPago() - PAGO DUPLICADO                       ║
    // ║      Escenario: Ya existe pago para ese pedido → IllegalStateException   ║
    // ╚══════════════════════════════════════════════════════════════════════════╝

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

    // ╔══════════════════════════════════════════════════════════════════════════╗
    // ║    TEST CASE 5: procesarPago() - MÉTODO DE PAGO INVÁLIDO                ║
    // ║    Escenario: String de método inválido → IllegalArgumentException       ║
    // ╚══════════════════════════════════════════════════════════════════════════╝

    @Test
    @DisplayName("Debería lanzar IllegalArgumentException con método de pago inválido")
    void deberiaLanzarExcepcionCuandoMetodoPagoEsInvalido() {
        // GIVEN: DTO con método de pago inválido
        PagoRequestDTO requestInvalido = new PagoRequestDTO(
                4L,
                new BigDecimal("50000"),
                "METODO_INEXISTENTE"  // No existe en el enum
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

    // ╔══════════════════════════════════════════════════════════════════════════╗
    // ║          TEST CASE 6: procesarPago() - MONTO MÍNIMO (CASO LÍMITE)       ║
    // ║          Escenario: Monto muy pequeño (0.01) → APROBADO                 ║
    // ╚══════════════════════════════════════════════════════════════════════════╝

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

        Pago pagoMinimo = Pago.builder()
                .id(5L)
                .pedidoId(5L)
                .monto(new BigDecimal("0.01"))
                .metodoPago(Pago.MetodoPago.TARJETA_CREDITO)
                .estado(Pago.EstadoPago.PENDIENTE)
                .build();

        when(pagoRepository.save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.PENDIENTE)))
                .thenReturn(pagoMinimo);

        when(intentoRepository.save(any(IntentoPago.class)))
                .thenReturn(IntentoPago.builder()
                        .id(1L)
                        .pago(pagoMinimo)
                        .numeroIntento(1)
                        .resultado(IntentoPago.ResultadoIntento.APROBADO)
                        .build());

        Pago pagoMinimoAprobado = Pago.builder()
                .id(5L)
                .pedidoId(5L)
                .monto(new BigDecimal("0.01"))
                .metodoPago(Pago.MetodoPago.TARJETA_CREDITO)
                .estado(Pago.EstadoPago.APROBADO)
                .codigoTransaccion("MIN123456789")
                .mensajeRespuesta("Pago aprobado exitosamente")
                .build();

        when(pagoRepository.save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.APROBADO)))
                .thenReturn(pagoMinimoAprobado);

        // WHEN: Se procesa el pago
        PagoResponseDTO response = pagoService.procesarPago(requestMinimo);

        // THEN: Debe estar APROBADO
        assertEquals("APROBADO", response.getEstado());
        assertEquals(new BigDecimal("0.01"), response.getMonto());
    }

    // ╔══════════════════════════════════════════════════════════════════════════╗
    // ║         TEST CASE 7: obtenerPago() - PAGO ENCONTRADO                    ║
    // ║         Escenario: ID válido → Retorna PagoResponseDTO                  ║
    // ╚══════════════════════════════════════════════════════════════════════════╝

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

    // ╔══════════════════════════════════════════════════════════════════════════╗
    // ║      TEST CASE 8: obtenerPago() - PAGO NO ENCONTRADO                    ║
    // ║      Escenario: ID inexistente → RecursoNoEncontradoException            ║
    // ╚══════════════════════════════════════════════════════════════════════════╝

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

    // ╔══════════════════════════════════════════════════════════════════════════╗
    // ║    TEST CASE 9: obtenerPagoPorPedido() - PAGO ENCONTRADO                ║
    // ║    Escenario: PedidoId válido → Retorna PagoResponseDTO                 ║
    // ╚══════════════════════════════════════════════════════════════════════════╝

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

    // ╔══════════════════════════════════════════════════════════════════════════╗
    // ║   TEST CASE 10: obtenerPagoPorPedido() - PAGO NO ENCONTRADO             ║
    // ║   Escenario: PedidoId inexistente → RecursoNoEncontradoException        ║
    // ╚══════════════════════════════════════════════════════════════════════════╝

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

    // ╔══════════════════════════════════════════════════════════════════════════╗
    // ║       TEST CASE 11: procesarPago() - VERIFICA CÓDIGO TRANSACCIÓN        ║
    // ║       Escenario: Se genera código de transacción único (UUID)            ║
    // ╚══════════════════════════════════════════════════════════════════════════╝

    @Test
    @DisplayName("Debería generar un código de transacción único al procesar pago")
    void deberiaGenerarCodigoTransaccionUnico() {
        // GIVEN: Configuración de mocks
        when(pagoRepository.findByPedidoId(1L))
                .thenReturn(Optional.empty());

        when(pagoRepository.save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.PENDIENTE)))
                .thenReturn(pagoPendiente);

        when(intentoRepository.save(any(IntentoPago.class)))
                .thenReturn(IntentoPago.builder()
                        .id(1L)
                        .pago(pagoPendiente)
                        .numeroIntento(1)
                        .resultado(IntentoPago.ResultadoIntento.APROBADO)
                        .build());

        when(pagoRepository.save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.APROBADO)))
                .thenReturn(pagoAprobado);

        // WHEN: Se procesa el pago
        PagoResponseDTO response1 = pagoService.procesarPago(requestDTO);

        // THEN: El código de transacción no es nulo
        assertNotNull(response1.getCodigoTransaccion());

        // THEN: El código tiene longitud válida (12 caracteres de UUID)
        assertEquals(12, response1.getCodigoTransaccion().length(),
                "El código debe tener 12 caracteres");

        // THEN: El código contiene solo caracteres válidos
        assertTrue(response1.getCodigoTransaccion().matches("[A-F0-9]{12}"),
                "El código debe contener solo hexadecimales mayúsculas");
    }

    // ╔══════════════════════════════════════════════════════════════════════════╗
    // ║    TEST CASE 12: procesarPago() - VERIFICA INTENTO REGISTRADO           ║
    // ║    Escenario: IntentoPago se crea y guarda correctamente                 ║
    // ╚══════════════════════════════════════════════════════════════════════════╝

    @Test
    @DisplayName("Debería registrar el intento de pago correctamente en base de datos")
    void deberiaRegistrarIntentoCorrectamente() {
        // GIVEN: Configuración de mocks
        when(pagoRepository.findByPedidoId(1L))
                .thenReturn(Optional.empty());

        when(pagoRepository.save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.PENDIENTE)))
                .thenReturn(pagoPendiente);

        when(pagoRepository.save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.APROBADO)))
                .thenReturn(pagoAprobado);

        when(intentoRepository.save(any(IntentoPago.class)))
                .thenReturn(IntentoPago.builder()
                        .id(1L)
                        .pago(pagoPendiente)
                        .numeroIntento(1)
                        .resultado(IntentoPago.ResultadoIntento.APROBADO)
                        .detalleError(null)
                        .build());

        // WHEN: Se procesa el pago
        pagoService.procesarPago(requestDTO);

        // THEN: Se verifica que el intento fue guardado
        verify(intentoRepository, times(1)).save(argThat(intento ->
                intento.getNumeroIntento() == 1 &&
                        intento.getResultado() == IntentoPago.ResultadoIntento.APROBADO &&
                        intento.getDetalleError() == null
        ));
    }

    // ╔══════════════════════════════════════════════════════════════════════════╗
    // ║  TEST CASE 13: procesarPago() - VERIFICA PAGO GUARDADO DOS VECES        ║
    // ║  Escenario: Primera vez en PENDIENTE, segunda en APROBADO/RECHAZADO     ║
    // ╚══════════════════════════════════════════════════════════════════════════╝

    @Test
    @DisplayName("Debería guardar el pago dos veces: primero PENDIENTE, luego APROBADO")
    void deberiaGuardarPagoDosVeces() {
        // GIVEN: Configuración de mocks
        when(pagoRepository.findByPedidoId(1L))
                .thenReturn(Optional.empty());

        Pago pagoPendienteGuardado = Pago.builder()
                .id(1L)
                .pedidoId(1L)
                .monto(new BigDecimal("500000"))
                .metodoPago(Pago.MetodoPago.TARJETA_CREDITO)
                .estado(Pago.EstadoPago.PENDIENTE)
                .build();

        Pago pagoAproGuar = Pago.builder()
                .id(1L)
                .pedidoId(1L)
                .monto(new BigDecimal("500000"))
                .metodoPago(Pago.MetodoPago.TARJETA_CREDITO)
                .estado(Pago.EstadoPago.APROBADO)
                .codigoTransaccion("ABC123DEF456")
                .mensajeRespuesta("Pago aprobado exitosamente")
                .build();

        when(pagoRepository.save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.PENDIENTE)))
                .thenReturn(pagoPendienteGuardado);

        when(intentoRepository.save(any(IntentoPago.class)))
                .thenReturn(IntentoPago.builder()
                        .id(1L)
                        .pago(pagoPendienteGuardado)
                        .numeroIntento(1)
                        .resultado(IntentoPago.ResultadoIntento.APROBADO)
                        .build());

        when(pagoRepository.save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.APROBADO)))
                .thenReturn(pagoAproGuar);

        // WHEN: Se procesa el pago
        pagoService.procesarPago(requestDTO);

        // THEN: save() se llama exactamente 2 veces
        verify(pagoRepository, times(2)).save(any(Pago.class));

        // THEN: La primera vez con PENDIENTE
        verify(pagoRepository, times(1)).save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.PENDIENTE
        ));

        // THEN: La segunda vez con APROBADO
        verify(pagoRepository, times(1)).save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.APROBADO
        ));
    }

    // ╔══════════════════════════════════════════════════════════════════════════╗
    // ║       TEST CASE 14: procesarPago() - INTENTO CON ERROR (RECHAZADO)      ║
    // ║       Escenario: Intento se crea con detalleError cuando monto > límite  ║
    // ╚══════════════════════════════════════════════════════════════════════════╝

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

        Pago pagoAltoRechazo = Pago.builder()
                .id(6L)
                .pedidoId(6L)
                .monto(new BigDecimal("2000000"))
                .metodoPago(Pago.MetodoPago.TARJETA_CREDITO)
                .estado(Pago.EstadoPago.PENDIENTE)
                .build();

        when(pagoRepository.save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.PENDIENTE)))
                .thenReturn(pagoAltoRechazo);

        when(intentoRepository.save(any(IntentoPago.class)))
                .thenReturn(IntentoPago.builder()
                        .id(1L)
                        .pago(pagoAltoRechazo)
                        .numeroIntento(1)
                        .resultado(IntentoPago.ResultadoIntento.RECHAZADO)
                        .detalleError("Monto excede el límite permitido")
                        .build());

        Pago pagoRechazo = Pago.builder()
                .id(6L)
                .pedidoId(6L)
                .monto(new BigDecimal("2000000"))
                .metodoPago(Pago.MetodoPago.TARJETA_CREDITO)
                .estado(Pago.EstadoPago.RECHAZADO)
                .codigoTransaccion("REJ123456789")
                .mensajeRespuesta("Monto excede el límite permitido")
                .build();

        when(pagoRepository.save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.RECHAZADO)))
                .thenReturn(pagoRechazo);

        // WHEN: Se procesa el pago
        pagoService.procesarPago(requestRechazado);

        // THEN: Se verifica que el intento contiene error
        verify(intentoRepository, times(1)).save(argThat(intento ->
                intento.getResultado() == IntentoPago.ResultadoIntento.RECHAZADO &&
                        intento.getDetalleError() != null &&
                        intento.getDetalleError().contains("Monto excede el límite permitido")
        ));
    }

    // ╔══════════════════════════════════════════════════════════════════════════╗
    // ║  TEST CASE 15: procesarPago() - CONVERSIÓN A DTO CORRECTA               ║
    // ║  Escenario: convertirADto() mapea todos los campos correctamente         ║
    // ╚══════════════════════════════════════════════════════════════════════════╝

    @Test
    @DisplayName("Debería convertir Pago a PagoResponseDTO con todos los campos correctos")
    void deberiaConvertirAPagoDTOCorrectamente() {
        // GIVEN: Configuración de mocks
        when(pagoRepository.findByPedidoId(1L))
                .thenReturn(Optional.empty());

        when(pagoRepository.save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.PENDIENTE)))
                .thenReturn(pagoPendiente);

        when(intentoRepository.save(any(IntentoPago.class)))
                .thenReturn(IntentoPago.builder()
                        .id(1L)
                        .pago(pagoPendiente)
                        .numeroIntento(1)
                        .resultado(IntentoPago.ResultadoIntento.APROBADO)
                        .build());

        Pago pagoCompleto = Pago.builder()
                .id(100L)
                .pedidoId(1L)
                .monto(new BigDecimal("500000"))
                .metodoPago(Pago.MetodoPago.TARJETA_CREDITO)
                .estado(Pago.EstadoPago.APROBADO)
                .codigoTransaccion("TRANS123")
                .mensajeRespuesta("Aprobado")
                .procesadoEn(LocalDateTime.of(2025, 1, 15, 10, 30, 0))
                .creadoEn(LocalDateTime.of(2025, 1, 15, 10, 25, 0))
                .build();

        when(pagoRepository.save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.APROBADO)))
                .thenReturn(pagoCompleto);

        // WHEN: Se procesa el pago
        PagoResponseDTO response = pagoService.procesarPago(requestDTO);

        // THEN: Verificar que todos los campos se mapean correctamente
        assertEquals(100L, response.getId(), "ID del pago");
        assertEquals(1L, response.getPedidoId(), "ID del pedido");
        assertEquals(new BigDecimal("500000"), response.getMonto(), "Monto");
        assertEquals("TARJETA_CREDITO", response.getMetodoPago(), "Método de pago en String");
        assertEquals("APROBADO", response.getEstado(), "Estado en String");
        assertEquals("TRANS123", response.getCodigoTransaccion(), "Código de transacción");
        assertEquals("Aprobado", response.getMensajeRespuesta(), "Mensaje");
        assertNotNull(response.getProcesadoEn(), "Fecha de procesamiento");
    }

    // ╔══════════════════════════════════════════════════════════════════════════╗
    // ║      TEST CASE 16: obtenerPago() - CARGA DATOS PARCIALMENTE LLENOS       ║
    // ║      Escenario: Pago sin código de transacción aún (PENDIENTE)           ║
    // ╚══════════════════════════════════════════════════════════════════════════╝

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

    // ╔══════════════════════════════════════════════════════════════════════════╗
    // ║      TEST CASE 17: procesarPago() - TODOS LOS MÉTODOS DE PAGO           ║
    // ║      Escenario: Verifica que todos los enums se convierten correctamente ║
    // ╚══════════════════════════════════════════════════════════════════════════╝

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

        Pago pagoDebito = Pago.builder()
                .id(7L)
                .pedidoId(7L)
                .monto(new BigDecimal("300000"))
                .metodoPago(Pago.MetodoPago.TARJETA_DEBITO)
                .estado(Pago.EstadoPago.PENDIENTE)
                .build();

        when(pagoRepository.save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.PENDIENTE)))
                .thenReturn(pagoDebito);

        when(intentoRepository.save(any(IntentoPago.class)))
                .thenReturn(IntentoPago.builder()
                        .id(1L)
                        .pago(pagoDebito)
                        .numeroIntento(1)
                        .resultado(IntentoPago.ResultadoIntento.APROBADO)
                        .build());

        Pago pagoDebitoAprobado = Pago.builder()
                .id(7L)
                .pedidoId(7L)
                .monto(new BigDecimal("300000"))
                .metodoPago(Pago.MetodoPago.TARJETA_DEBITO)
                .estado(Pago.EstadoPago.APROBADO)
                .codigoTransaccion("DEB123456789")
                .mensajeRespuesta("Pago aprobado exitosamente")
                .build();

        when(pagoRepository.save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.APROBADO)))
                .thenReturn(pagoDebitoAprobado);

        // WHEN: Se procesa
        PagoResponseDTO response = pagoService.procesarPago(requestDebito);

        // THEN: Método de pago correcto
        assertEquals("TARJETA_DEBITO", response.getMetodoPago());
        assertEquals("APROBADO", response.getEstado());
    }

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

        Pago pagoPaypal = Pago.builder()
                .id(8L)
                .pedidoId(8L)
                .monto(new BigDecimal("150000"))
                .metodoPago(Pago.MetodoPago.PAYPAL)
                .estado(Pago.EstadoPago.PENDIENTE)
                .build();

        when(pagoRepository.save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.PENDIENTE)))
                .thenReturn(pagoPaypal);

        when(intentoRepository.save(any(IntentoPago.class)))
                .thenReturn(IntentoPago.builder()
                        .id(1L)
                        .pago(pagoPaypal)
                        .numeroIntento(1)
                        .resultado(IntentoPago.ResultadoIntento.APROBADO)
                        .build());

        Pago pagoPaypalAprobado = Pago.builder()
                .id(8L)
                .pedidoId(8L)
                .monto(new BigDecimal("150000"))
                .metodoPago(Pago.MetodoPago.PAYPAL)
                .estado(Pago.EstadoPago.APROBADO)
                .codigoTransaccion("PAY123456789")
                .mensajeRespuesta("Pago aprobado exitosamente")
                .build();

        when(pagoRepository.save(argThat(p ->
                p.getEstado() == Pago.EstadoPago.APROBADO)))
                .thenReturn(pagoPaypalAprobado);

        // WHEN: Se procesa
        PagoResponseDTO response = pagoService.procesarPago(requestPaypal);

        // THEN: Método de pago correcto
        assertEquals("PAYPAL", response.getMetodoPago());
        assertEquals("APROBADO", response.getEstado());
    }
}