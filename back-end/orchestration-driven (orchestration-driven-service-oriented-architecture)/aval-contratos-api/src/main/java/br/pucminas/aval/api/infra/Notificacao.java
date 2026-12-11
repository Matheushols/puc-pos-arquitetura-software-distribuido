package br.pucminas.aval.api.infra;

import java.util.UUID;

public record Notificacao(UUID clienteId, UUID pedidoId, String mensagem) {
}
