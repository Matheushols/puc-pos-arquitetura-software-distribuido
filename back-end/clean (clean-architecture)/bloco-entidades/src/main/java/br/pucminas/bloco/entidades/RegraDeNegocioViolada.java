package br.pucminas.bloco.entidades;

/** Base of the exceptions an enterprise rule raises. Use cases translate each one into an output port call. */
public abstract class RegraDeNegocioViolada extends RuntimeException {

    protected RegraDeNegocioViolada(String mensagem) {
        super(mensagem);
    }
}
