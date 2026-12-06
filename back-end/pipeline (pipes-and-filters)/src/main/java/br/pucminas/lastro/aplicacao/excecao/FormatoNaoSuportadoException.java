package br.pucminas.lastro.aplicacao.excecao;

/** The content is not OFX, and the account has no CSV layout to read it with. */
public class FormatoNaoSuportadoException extends RuntimeException {

    public FormatoNaoSuportadoException() {
        super("O arquivo não é OFX e a conta não tem layout de CSV cadastrado.");
    }
}
