package br.pucminas.volta.carteira.persistencia;

import br.pucminas.volta.carteira.dominio.TipoLancamento;

import java.math.BigDecimal;

public record SomaPorTipo(TipoLancamento tipo, BigDecimal soma, long quantidade) {
}
