package br.pucminas.bloco.casosdeuso.fechamento;

import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.CondominioId;

public record PedidoFechamento(Solicitante solicitante, CondominioId condominio, Competencia competencia) {
}
