package br.pucminas.hospeda.webhooks;

import java.util.Arrays;
import java.util.Optional;

/** RF07: the booking events a partner can subscribe to. */
public enum EventoReserva {

    CRIADA("reserva.criada"),
    ALTERADA("reserva.alterada"),
    CANCELADA("reserva.cancelada");

    private final String nome;

    EventoReserva(String nome) {
        this.nome = nome;
    }

    public String nome() {
        return nome;
    }

    public static Optional<EventoReserva> porNome(String nome) {
        return Arrays.stream(values()).filter(e -> e.nome.equals(nome)).findFirst();
    }
}
