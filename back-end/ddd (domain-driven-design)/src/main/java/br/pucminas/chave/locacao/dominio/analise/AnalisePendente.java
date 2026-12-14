package br.pucminas.chave.locacao.dominio.analise;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** RN-L07: the lease needs an approved analysis. */
public class AnalisePendente extends ExcecaoDeDominio {

    public AnalisePendente() {
        super(Natureza.CONFLITO, "O inquilino ainda não foi analisado");
    }
}
