package br.pucminas.navalha.modelo.excecoes;

/** Section 18 (Broken Access Control): the panel user tried to act on another salon or another professional. */
public class AcessoNegadoException extends RuntimeException {

    public AcessoNegadoException() {
        super("Acesso negado");
    }
}
