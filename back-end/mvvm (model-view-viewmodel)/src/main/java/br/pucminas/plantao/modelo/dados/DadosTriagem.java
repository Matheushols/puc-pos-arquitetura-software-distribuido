package br.pucminas.plantao.modelo.dados;

import br.pucminas.plantao.modelo.entidades.Cor;
import br.pucminas.plantao.modelo.entidades.SinaisVitais;

/** RF02: the assessment the nurse sends. */
public record DadosTriagem(String queixa, SinaisVitais sinais, Cor cor) {
}
