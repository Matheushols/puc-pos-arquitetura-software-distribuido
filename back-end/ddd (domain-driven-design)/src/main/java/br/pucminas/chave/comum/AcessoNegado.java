package br.pucminas.chave.comum;

/** Section 20: the person is not a party to what they tried to see or change. */
public class AcessoNegado extends ExcecaoDeDominio {

    public AcessoNegado(String motivo) {
        super(Natureza.PROIBIDA, motivo);
    }
}
