package br.pucminas.pulso.acesso.negocio.erros;

/** A unique record already exists (409). */
public class CadastroDuplicadoException extends RuntimeException {

    public CadastroDuplicadoException(String mensagem) {
        super(mensagem);
    }
}
