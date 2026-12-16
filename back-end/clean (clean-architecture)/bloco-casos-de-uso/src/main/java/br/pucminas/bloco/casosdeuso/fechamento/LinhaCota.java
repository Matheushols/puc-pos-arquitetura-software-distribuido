package br.pucminas.bloco.casosdeuso.fechamento;

import br.pucminas.bloco.entidades.Dinheiro;
import br.pucminas.bloco.entidades.FracaoIdeal;

public record LinhaCota(String unidade, FracaoIdeal fracao, Dinheiro valor) {
}
