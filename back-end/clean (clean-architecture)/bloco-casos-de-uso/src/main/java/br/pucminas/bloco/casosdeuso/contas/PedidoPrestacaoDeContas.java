package br.pucminas.bloco.casosdeuso.contas;

import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.CondominioId;

public record PedidoPrestacaoDeContas(Solicitante solicitante, CondominioId condominio, Competencia competencia) {
}
