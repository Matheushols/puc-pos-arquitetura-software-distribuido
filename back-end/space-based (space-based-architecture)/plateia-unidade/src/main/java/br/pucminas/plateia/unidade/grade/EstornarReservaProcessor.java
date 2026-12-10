package br.pucminas.plateia.unidade.grade;

import br.pucminas.plateia.modelo.EstadoReserva;
import br.pucminas.plateia.modelo.Reserva;
import com.hazelcast.map.EntryProcessor;

import java.util.Map;

/** RN12: EXPIRADA to ESTORNADA when a payment arrives late. Returns the refunded reservation, or null. */
public record EstornarReservaProcessor(String idPagamento) implements EntryProcessor<String, Reserva, Reserva> {

    @Override
    public Reserva process(Map.Entry<String, Reserva> entrada) {
        Reserva reserva = entrada.getValue();
        if (reserva == null) {
            return null;
        }
        if (reserva.estado() == EstadoReserva.ESTORNADA) {
            return reserva;
        }
        if (reserva.estado() != EstadoReserva.EXPIRADA) {
            return null;
        }
        Reserva estornada = reserva.estornar(idPagamento);
        entrada.setValue(estornada);
        return estornada;
    }
}
