package com.ms.pago.pago.service;


import com.ms.pago.pago.dto.PagoRequestDTO;
import com.ms.pago.pago.dto.PagoResponseDTO;
import com.ms.pago.pago.exception.RecursoNoEncontradoException;
import com.ms.pago.pago.model.IntentoPago;
import com.ms.pago.pago.model.Pago;
import com.ms.pago.pago.repository.IntentoPagoRepository;
import com.ms.pago.pago.repository.PagoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional
public class PagoService {
    private final PagoRepository pagoRepository;
    private final IntentoPagoRepository intentoRepository;

    public PagoResponseDTO procesarPago(PagoRequestDTO dto) {
        // 1. Validar que no exista ya un pago para ese pedido
        pagoRepository.findByPedidoId(dto.getPedidoId()).ifPresent(p -> {
            throw new IllegalStateException("Ya existe un pago para el pedido " + dto.getPedidoId());
        });

        // 2. Crear el pago en estado PENDIENTE
        Pago pago = Pago.builder()
                .pedidoId(dto.getPedidoId())
                .monto(dto.getMonto())
                .metodoPago(Pago.MetodoPago.valueOf(dto.getMetodoPago()))
                .estado(Pago.EstadoPago.PENDIENTE)
                .build();
        pago = pagoRepository.save(pago);
        log.info("Pago creado para pedido {}: estado PENDIENTE", dto.getPedidoId());

        // 3. Simular procesamiento: regla → montos > 1,000,000 se rechazan
        boolean aprobado = dto.getMonto().compareTo(new java.math.BigDecimal("1000000")) <= 0;
        String codigoTransaccion = UUID.randomUUID().toString().substring(0, 12).toUpperCase();
        String mensaje = aprobado ? "Pago aprobado exitosamente" : "Monto excede el límite permitido";

        IntentoPago intento = IntentoPago.builder()
                .pago(pago)
                .numeroIntento(1)
                .resultado(aprobado ? IntentoPago.ResultadoIntento.APROBADO : IntentoPago.ResultadoIntento.RECHAZADO)
                .detalleError(aprobado ? null : mensaje)
                .build();
        intentoRepository.save(intento);

        pago.setEstado(aprobado ? Pago.EstadoPago.APROBADO : Pago.EstadoPago.RECHAZADO);
        pago.setCodigoTransaccion(codigoTransaccion);
        pago.setMensajeRespuesta(mensaje);
        pago.setProcesadoEn(LocalDateTime.now());
        pago = pagoRepository.save(pago);

        log.info("Pago {} para pedido {}: {}", pago.getId(), dto.getPedidoId(), pago.getEstado());
        return convertirADto(pago);
    }

    @Transactional(readOnly = true)
    public PagoResponseDTO obtenerPago(Long id) {
        Pago pago = pagoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pago no encontrado con ID: " + id));
        return convertirADto(pago);
    }

    @Transactional(readOnly = true)
    public PagoResponseDTO obtenerPagoPorPedido(Long pedidoId) {
        Pago pago = pagoRepository.findByPedidoId(pedidoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Pago no encontrado para el pedido: " + pedidoId));
        return convertirADto(pago);
    }

    private PagoResponseDTO convertirADto(Pago pago) {
        return PagoResponseDTO.builder()
                .id(pago.getId())
                .pedidoId(pago.getPedidoId())
                .monto(pago.getMonto())
                .metodoPago(pago.getMetodoPago().name())
                .estado(pago.getEstado().name())
                .codigoTransaccion(pago.getCodigoTransaccion())
                .mensajeRespuesta(pago.getMensajeRespuesta())
                .procesadoEn(pago.getProcesadoEn())
                .build();
    }
}
