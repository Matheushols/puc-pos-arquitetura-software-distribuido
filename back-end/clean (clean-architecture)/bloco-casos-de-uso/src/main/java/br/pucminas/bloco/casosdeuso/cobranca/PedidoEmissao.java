package br.pucminas.bloco.casosdeuso.cobranca;

import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.CondominioId;

public record PedidoEmissao(Solicitante solicitante, CondominioId condominio, Competencia competencia) {
}
