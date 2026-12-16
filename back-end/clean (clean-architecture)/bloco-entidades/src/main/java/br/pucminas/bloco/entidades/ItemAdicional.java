package br.pucminas.bloco.entidades;

import java.util.Objects;
import java.util.UUID;

/**
 * An amount added to the next charge of a unit: a booking fee (RN13) or, when a booking already billed is
 * cancelled in time, the refund of that fee, with a negative value.
 */
public record ItemAdicional(UUID id, ReservaId reserva, String descricao, Dinheiro valor) {

    public ItemAdicional {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(descricao, "descricao");
        Objects.requireNonNull(valor, "valor");
    }

    public static ItemAdicional taxaDeReserva(Reserva reserva) {
        return new ItemAdicional(UUID.randomUUID(), reserva.id(), reserva.descricaoDaTaxa(), reserva.area().taxa());
    }

    public static ItemAdicional estornoDaTaxa(Reserva reserva) {
        return new ItemAdicional(UUID.randomUUID(), reserva.id(), "Estorno: " + reserva.descricaoDaTaxa(),
                reserva.area().taxa().negativo());
    }
}
