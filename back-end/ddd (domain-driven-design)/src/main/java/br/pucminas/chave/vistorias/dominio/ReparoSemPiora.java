package br.pucminas.chave.vistorias.dominio;

import br.pucminas.chave.comum.ExcecaoDeDominio;

/** RN-V02: only an item in a worse state than at the entry, beyond natural wear, becomes a repair. */
public class ReparoSemPiora extends ExcecaoDeDominio {

    public ReparoSemPiora(String item, EstadoItem entrada, EstadoItem saida) {
        super(Natureza.REGRA_VIOLADA, "O item " + item + " estava " + entrada + " na entrada e está " + saida
                + ": desgaste natural não é reparo");
    }
}
