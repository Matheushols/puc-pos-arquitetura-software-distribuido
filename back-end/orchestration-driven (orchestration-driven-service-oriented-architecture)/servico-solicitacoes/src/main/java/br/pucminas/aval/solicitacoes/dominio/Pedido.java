package br.pucminas.aval.solicitacoes.dominio;

import br.pucminas.aval.fluxo.Situacao;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** What this service keeps of a request: who asked, and where its process runs. The state lives in the flow. */
public record Pedido(UUID id, String cpfHash, BigDecimal valor, int prazoMeses, String workflowId, String runId,
                     Situacao situacaoResumo, boolean finalizado, Instant criadoEm) {
}
