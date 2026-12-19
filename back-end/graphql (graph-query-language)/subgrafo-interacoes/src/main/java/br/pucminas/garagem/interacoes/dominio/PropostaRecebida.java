package br.pucminas.garagem.interacoes.dominio;

import java.util.UUID;

/** Published inside the process after the transaction, to reach the seller's open screens (RF11). */
public record PropostaRecebida(UUID vendedorId, Proposta proposta) {
}
