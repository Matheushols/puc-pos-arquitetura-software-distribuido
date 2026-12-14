package br.pucminas.chave.vistorias.dominio;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** RN-V03: a repair is disputed within 5 days. */
public class PrazoDeContestacaoEncerrado extends ExcecaoDeDominio {

    public PrazoDeContestacaoEncerrado() {
        super(Natureza.EXPIRADA, "O prazo de 5 dias para contestar este reparo acabou");
    }
}
