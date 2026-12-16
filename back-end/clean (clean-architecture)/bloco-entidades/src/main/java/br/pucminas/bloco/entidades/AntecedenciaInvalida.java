package br.pucminas.bloco.entidades;

/** RN10: bookings are made between 3 and 60 days in advance. */
public class AntecedenciaInvalida extends RegraDeNegocioViolada {

    public AntecedenciaInvalida(long dias) {
        super("reserva com " + dias + " dias de antecedência; o permitido é de " + Reserva.ANTECEDENCIA_MINIMA_DIAS
                + " a " + Reserva.ANTECEDENCIA_MAXIMA_DIAS + " dias");
    }
}
