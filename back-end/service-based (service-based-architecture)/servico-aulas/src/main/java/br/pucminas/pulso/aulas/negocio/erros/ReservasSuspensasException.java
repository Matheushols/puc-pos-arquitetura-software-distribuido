package br.pucminas.pulso.aulas.negocio.erros;

/** RN07 and RN11: financial block or no-show penalty (422). */
public class ReservasSuspensasException extends RuntimeException {

    public ReservasSuspensasException(String mensagem) {
        super(mensagem);
    }
}
