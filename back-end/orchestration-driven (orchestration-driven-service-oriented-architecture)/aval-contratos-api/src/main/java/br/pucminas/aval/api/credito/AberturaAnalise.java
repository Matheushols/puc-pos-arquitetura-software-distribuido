package br.pucminas.aval.api.credito;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/** @param cpf only to stop an analyst from deciding their own request (section 17); stored as a hash */
public record AberturaAnalise(UUID pedidoId, String cpf, BigDecimal valor, BigDecimal renda, List<String> motivos) {
}
