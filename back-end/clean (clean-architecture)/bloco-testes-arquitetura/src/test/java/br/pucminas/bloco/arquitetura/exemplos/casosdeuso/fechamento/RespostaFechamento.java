package br.pucminas.bloco.arquitetura.exemplos.casosdeuso.fechamento;

import br.pucminas.bloco.entidades.Condominio;
import br.pucminas.bloco.entidades.Dinheiro;

/** T22, on purpose: a response model that hands the presenter the whole entity. */
public record RespostaFechamento(Condominio condominio, Dinheiro totalRateado) {
}
