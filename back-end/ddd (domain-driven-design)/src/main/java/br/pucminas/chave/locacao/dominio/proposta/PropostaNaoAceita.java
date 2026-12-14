package br.pucminas.chave.locacao.dominio.proposta;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** RN-L07: analysis and lease only come after an accepted proposal. */
public class PropostaNaoAceita extends ExcecaoDeDominio {

    public PropostaNaoAceita() {
        super(Natureza.CONFLITO, "A proposta ainda não foi aceita");
    }
}
