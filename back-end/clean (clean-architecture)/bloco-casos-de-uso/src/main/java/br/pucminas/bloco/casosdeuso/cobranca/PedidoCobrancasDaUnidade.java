package br.pucminas.bloco.casosdeuso.cobranca;

import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.entidades.UnidadeId;

public record PedidoCobrancasDaUnidade(Solicitante solicitante, UnidadeId unidade) {
}
