package br.pucminas.bloco.casosdeuso.despesas;

import br.pucminas.bloco.entidades.Categoria;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.DespesaId;
import br.pucminas.bloco.entidades.Dinheiro;

public record RespostaDespesa(DespesaId id, Competencia competencia, Categoria categoria, String descricao,
                              Dinheiro valor) {
}
