package br.pucminas.chave.locacao.dominio.proposta;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** RN-L02: each round is valid for 48 hours. */
public class PropostaExpirada extends ExcecaoDeDominio {

    public PropostaExpirada() {
        super(Natureza.EXPIRADA, "A proposta expirou: a última rodada ficou mais de 48 horas sem resposta");
    }
}
