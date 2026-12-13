package br.pucminas.plantao.apresentacao.indicadores;

import br.pucminas.plantao.modelo.entidades.Cor;

/** RN12, one colour, already formatted: "≈ 31 min", "0 de 3 (0%)". */
public record LinhaIndicador(Cor cor, String rotulo, int atendidos, String esperaMedia, String noPrazo) {
}
