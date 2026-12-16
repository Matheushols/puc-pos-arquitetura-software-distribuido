package br.pucminas.bloco.casosdeuso.cobranca;

import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.entidades.CondominioId;

public record PedidoInadimplencia(Solicitante solicitante, CondominioId condominio) {
}
