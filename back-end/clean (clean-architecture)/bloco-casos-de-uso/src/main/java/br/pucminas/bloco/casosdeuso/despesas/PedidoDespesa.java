package br.pucminas.bloco.casosdeuso.despesas;

import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.entidades.Categoria;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.Dinheiro;

public record PedidoDespesa(Solicitante solicitante, CondominioId condominio, Competencia competencia,
                            Categoria categoria, String descricao, Dinheiro valor) {
}
