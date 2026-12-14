package br.pucminas.chave.locacao.dominio.analise;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** The tenant of this proposal was already analysed. */
public class AnaliseJaRealizada extends ExcecaoDeDominio {

    public AnaliseJaRealizada() {
        super(Natureza.CONFLITO, "O inquilino desta proposta já foi analisado");
    }
}
