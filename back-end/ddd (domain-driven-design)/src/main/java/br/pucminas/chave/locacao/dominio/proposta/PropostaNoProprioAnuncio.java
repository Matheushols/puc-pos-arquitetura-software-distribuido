package br.pucminas.chave.locacao.dominio.proposta;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** The owner cannot make a proposal on their own ad. */
public class PropostaNoProprioAnuncio extends ExcecaoDeDominio {

    public PropostaNoProprioAnuncio() {
        super(Natureza.REGRA_VIOLADA, "O proprietário não pode fazer proposta no próprio anúncio");
    }
}
