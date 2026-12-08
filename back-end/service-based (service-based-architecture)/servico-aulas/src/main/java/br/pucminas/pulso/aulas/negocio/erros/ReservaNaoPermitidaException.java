package br.pucminas.pulso.aulas.negocio.erros;

/** RN06 and RN07: window, unit or time range refused the reservation (422). */
public class ReservaNaoPermitidaException extends RuntimeException {

    public ReservaNaoPermitidaException(String mensagem) {
        super(mensagem);
    }
}
