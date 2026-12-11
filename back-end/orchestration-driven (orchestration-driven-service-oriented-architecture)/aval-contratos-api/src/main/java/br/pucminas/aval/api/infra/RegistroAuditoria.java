package br.pucminas.aval.api.infra;

import java.util.UUID;

/** @param ator who decided: "orquestrador", an analyst, the customer */
public record RegistroAuditoria(UUID pedidoId, String passo, String detalhe, String ator) {
}
