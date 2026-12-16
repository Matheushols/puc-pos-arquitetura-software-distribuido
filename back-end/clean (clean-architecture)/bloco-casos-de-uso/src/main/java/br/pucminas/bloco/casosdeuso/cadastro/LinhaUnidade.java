package br.pucminas.bloco.casosdeuso.cadastro;

import br.pucminas.bloco.entidades.FracaoIdeal;
import br.pucminas.bloco.entidades.UnidadeId;

public record LinhaUnidade(UnidadeId id, String identificacao, FracaoIdeal fracao) {
}
