package br.pucminas.chave.locacao.dominio.proposta;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** RN-L01: the parties take turns; nobody answers their own offer. */
public class NaoEhSuaVez extends ExcecaoDeDominio {

    public NaoEhSuaVez() {
        super(Natureza.CONFLITO, "A última oferta é sua: aguarde a resposta da outra parte");
    }
}
