package br.pucminas.pulso.aulas.negocio.erros;

/** RN08: the waiting list already has 10 people (422). */
public class FilaCheiaException extends RuntimeException {

    public FilaCheiaException(String mensagem) {
        super(mensagem);
    }
}
