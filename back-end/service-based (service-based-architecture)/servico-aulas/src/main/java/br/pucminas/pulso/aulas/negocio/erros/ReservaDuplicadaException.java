package br.pucminas.pulso.aulas.negocio.erros;

/** RN08: the student already has a reservation in this class (409). */
public class ReservaDuplicadaException extends RuntimeException {

    public ReservaDuplicadaException(String mensagem) {
        super(mensagem);
    }
}
