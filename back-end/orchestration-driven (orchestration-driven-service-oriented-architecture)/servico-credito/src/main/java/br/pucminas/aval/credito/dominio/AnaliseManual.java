package br.pucminas.aval.credito.dominio;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** A request waiting for an analyst. The CPF is only kept as a keyed hash. */
public record AnaliseManual(UUID id, UUID pedidoId, String cpfHash, BigDecimal valor, BigDecimal renda, String motivo,
                            StatusAnalise status, String analista, String parecer, Instant abertaEm,
                            Instant decididaEm) {
}
