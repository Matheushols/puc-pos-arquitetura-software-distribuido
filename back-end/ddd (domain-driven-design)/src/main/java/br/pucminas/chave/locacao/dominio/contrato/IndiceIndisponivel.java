package br.pucminas.chave.locacao.dominio.contrato;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** The index source has not published the months needed for the review yet. */
public class IndiceIndisponivel extends ExcecaoDeDominio {

    public IndiceIndisponivel(String detalhe) {
        super(Natureza.CONFLITO, "Índice indisponível: " + detalhe);
    }
}
