package br.pucminas.chave.locacao.dominio.proposta;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** RN-L01: at most 5 rounds of negotiation. */
public class LimiteDeRodadasAtingido extends ExcecaoDeDominio {

    public LimiteDeRodadasAtingido(int rodadas) {
        super(Natureza.REGRA_VIOLADA, "A negociação já tem " + rodadas + " rodadas, o máximo permitido");
    }
}
