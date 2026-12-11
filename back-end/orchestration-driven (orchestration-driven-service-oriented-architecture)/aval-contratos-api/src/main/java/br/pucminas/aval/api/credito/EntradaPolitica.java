package br.pucminas.aval.api.credito;

import java.math.BigDecimal;
import java.util.UUID;

/** Everything the credit policy needs; the flow only gathers it and reads the decision. */
public record EntradaPolitica(UUID pedidoId, BigDecimal valor, int prazoMeses, BigDecimal renda,
                              ResultadoBiro biro, NivelRisco risco) {
}
