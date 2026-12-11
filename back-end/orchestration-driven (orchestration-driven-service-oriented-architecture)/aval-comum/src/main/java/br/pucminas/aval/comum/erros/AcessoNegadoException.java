package br.pucminas.aval.comum.erros;

/** 403: the caller is known but may not act on this resource (section 17). */
public class AcessoNegadoException extends RuntimeException {

    public AcessoNegadoException(String mensagem) {
        super(mensagem);
    }
}
