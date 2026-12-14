package br.pucminas.chave.financeiro.dominio;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** The settlement needs the move-out date and the penalty, which come with RescisaoSolicitada. */
public class SaidaAindaNaoRegistrada extends ExcecaoDeDominio {

    public SaidaAindaNaoRegistrada() {
        super(Natureza.CONFLITO, "A saída do inquilino ainda não chegou ao Financeiro");
    }
}
