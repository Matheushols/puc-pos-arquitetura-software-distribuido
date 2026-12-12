package br.pucminas.navalha.arquitetura.violacoes.web.tela;

import br.pucminas.navalha.modelo.entidades.Agendamento;

/** Deliberately wrong, for T25: a screen record carrying a JPA entity to the View. */
public record TelaComEntidade(Agendamento agendamento) {
}
