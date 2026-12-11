package br.pucminas.aval.api.pagamentos;

import java.math.BigDecimal;
import java.util.UUID;

/** @param cpf the key must belong to it (RN15) */
public record Deposito(UUID pedidoId, String cpf, String chave, BigDecimal valor) {
}
