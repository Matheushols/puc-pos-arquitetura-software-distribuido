package br.pucminas.chave.locacao.dominio.analise;

import br.pucminas.chave.comum.ExcecaoDeDominio;
import br.pucminas.chave.comum.Dinheiro;

/** RN-L04: proven income of at least 3 rents. */
public class RendaInsuficiente extends ExcecaoDeDominio {

    public RendaInsuficiente(Dinheiro renda, Dinheiro minimo) {
        super(Natureza.REGRA_VIOLADA, "Renda de " + renda.formatado() + " abaixo do mínimo de " + minimo.formatado());
    }
}
