package br.pucminas.chave.financeiro.dominio;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** A charge is paid or compensated only once. */
public class CobrancaJaPaga extends ExcecaoDeDominio {

    public CobrancaJaPaga(CobrancaId id) {
        super(Natureza.CONFLITO, "A cobrança " + id + " já foi quitada");
    }
}
