package br.pucminas.chave.financeiro.dominio;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** RN-F05: the deposit is settled once. */
public class CaucaoJaAcertada extends ExcecaoDeDominio {

    public CaucaoJaAcertada() {
        super(Natureza.CONFLITO, "A caução deste contrato já foi acertada");
    }
}
