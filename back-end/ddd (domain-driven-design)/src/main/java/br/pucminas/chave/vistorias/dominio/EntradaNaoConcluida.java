package br.pucminas.chave.vistorias.dominio;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** RN-V01: the exit inspection compares with the entry one, which must be concluded. */
public class EntradaNaoConcluida extends ExcecaoDeDominio {

    public EntradaNaoConcluida() {
        super(Natureza.REGRA_VIOLADA, "A vistoria de entrada deste contrato não foi concluída");
    }
}
