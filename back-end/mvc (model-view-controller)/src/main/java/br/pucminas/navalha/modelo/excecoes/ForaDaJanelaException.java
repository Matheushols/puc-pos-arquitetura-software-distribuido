package br.pucminas.navalha.modelo.excecoes;

/** RN04: bookings go at most the salon's window of days ahead, and never to the past. */
public class ForaDaJanelaException extends RegraNegocioException {

    public ForaDaJanelaException(int janelaDias) {
        super("Escolha um dia entre hoje e os próximos " + janelaDias + " dias.");
    }
}
