package br.pucminas.chave.locacao.dominio.contrato;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** A proposal gives rise to at most one lease. */
public class PropostaJaTemContrato extends ExcecaoDeDominio {

    public PropostaJaTemContrato() {
        super(Natureza.CONFLITO, "Esta proposta já tem contrato");
    }
}
