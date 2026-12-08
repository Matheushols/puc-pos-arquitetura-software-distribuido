package br.pucminas.pulso.financeiro.negocio;

import br.pucminas.pulso.financeiro.dominio.Encargos;
import br.pucminas.pulso.financeiro.dominio.Mensalidade;

/** A monthly fee with what it would cost to pay it today. */
public record MensalidadeAtualizada(Mensalidade mensalidade, Encargos encargosHoje) {
}
