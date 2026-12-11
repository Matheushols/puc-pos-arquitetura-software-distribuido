package br.pucminas.aval.api.credito;

import java.math.BigDecimal;
import java.util.UUID;

public record AvaliacaoFraude(UUID pedidoId, String cpf, BigDecimal valor, BigDecimal renda, String chavePix) {
}
