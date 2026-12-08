package br.pucminas.pulso.financeiro.negocio;

import br.pucminas.pulso.financeiro.dominio.Mensalidade;

/** The first monthly fee and whether this call created it or found it from an earlier call. */
public record ResultadoCobranca(Mensalidade mensalidade, boolean criada) {
}
