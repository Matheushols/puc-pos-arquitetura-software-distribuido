package br.pucminas.aval.pagamentos.dominio;

import java.math.BigDecimal;
import java.util.UUID;

public record Reserva(UUID id, UUID pedidoId, BigDecimal valor, StatusReserva status) {
}
