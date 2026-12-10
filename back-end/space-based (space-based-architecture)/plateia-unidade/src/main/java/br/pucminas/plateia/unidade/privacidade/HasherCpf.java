package br.pucminas.plateia.unidade.privacidade;

/** LGPD (section 6.2): the grid and the events only see the CPF as a keyed hash. */
public class HasherCpf {

    private final Hmac hmac;

    public HasherCpf(String segredo) {
        this.hmac = new Hmac(segredo);
    }

    public String hash(String cpfNormalizado) {
        return hmac.assinarHex(cpfNormalizado);
    }
}
