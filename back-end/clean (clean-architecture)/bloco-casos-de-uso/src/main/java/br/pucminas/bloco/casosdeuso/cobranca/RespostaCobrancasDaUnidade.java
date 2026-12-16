package br.pucminas.bloco.casosdeuso.cobranca;

import br.pucminas.bloco.entidades.UnidadeId;

import java.util.List;

public record RespostaCobrancasDaUnidade(UnidadeId id, String unidade, List<LinhaCobrancaDaUnidade> cobrancas) {
}
