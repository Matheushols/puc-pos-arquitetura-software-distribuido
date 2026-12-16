package br.pucminas.bloco.casosdeuso.cadastro;

import br.pucminas.bloco.entidades.CondominioId;

import java.util.List;

public record RespostaUnidades(CondominioId condominio, String nome, List<LinhaUnidade> unidades) {
}
