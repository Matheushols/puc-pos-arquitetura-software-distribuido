package br.pucminas.aval.api.pagamentos;

import java.math.BigDecimal;
import java.util.UUID;

public record NovaReserva(UUID pedidoId, BigDecimal valor) {
}
