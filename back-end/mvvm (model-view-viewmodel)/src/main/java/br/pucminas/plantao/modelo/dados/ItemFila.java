package br.pucminas.plantao.modelo.dados;

import br.pucminas.plantao.modelo.entidades.Cor;

import java.time.Instant;
import java.util.UUID;

/** A waiting patient as the queue shows them: display name only, never the full name (section 18). */
public record ItemFila(UUID atendimentoId, String senha, String nomeExibicao, Cor cor, String queixa,
                       Instant entradaNaCor, Instant fimDaTriagem) {
}
