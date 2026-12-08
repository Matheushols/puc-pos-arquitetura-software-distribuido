package br.pucminas.pulso.acesso.negocio.erros;

/** A turnstile key asking as another turnstile (403, section 17). */
public class CatracaNaoAutorizadaException extends RuntimeException {

    public CatracaNaoAutorizadaException(String mensagem) {
        super(mensagem);
    }
}
