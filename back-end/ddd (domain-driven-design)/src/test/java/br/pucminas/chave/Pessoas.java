package br.pucminas.chave;

import br.pucminas.chave.comum.PessoaId;

/** The sample people of application.yml, as in the example of section 18. */
public final class Pessoas {

    public static final PessoaId ANTONIO = PessoaId.de("00000000-0000-0000-0000-00000000a001");
    public static final PessoaId CARLA = PessoaId.de("00000000-0000-0000-0000-00000000c001");
    public static final PessoaId BRUNO = PessoaId.de("00000000-0000-0000-0000-00000000b001");
    public static final PessoaId DIANA = PessoaId.de("00000000-0000-0000-0000-00000000d001");

    private Pessoas() {
    }
}
