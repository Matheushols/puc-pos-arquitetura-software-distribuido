package br.pucminas.pulso.financeiro.negocio;

import br.pucminas.pulso.financeiro.dominio.Pagamento;

/** A payment and whether it was recorded now or had already been recorded (repeated webhook). */
public record ResultadoPagamento(Pagamento pagamento, boolean repetido) {
}
