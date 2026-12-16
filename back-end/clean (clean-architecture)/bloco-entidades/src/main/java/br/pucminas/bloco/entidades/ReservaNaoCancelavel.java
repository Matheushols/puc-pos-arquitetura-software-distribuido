package br.pucminas.bloco.entidades;

/** Only a confirmed booking whose day has not passed can be cancelled. */
public class ReservaNaoCancelavel extends RegraDeNegocioViolada {

    public ReservaNaoCancelavel(ReservaId id, StatusReserva status) {
        super("a reserva " + id + " está " + status + " e não pode ser cancelada");
    }
}
