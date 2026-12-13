package br.pucminas.plantao.modelo.dados;

import br.pucminas.plantao.modelo.entidades.Cor;

import java.time.Instant;

/** What the indicators need from a visit that was called: its colour and the three instants that matter. */
public record AtendimentoChamado(String senha, Cor cor, Instant fimDaTriagem, Instant entradaNaCor,
                                 Instant chamadoEm) {
}
