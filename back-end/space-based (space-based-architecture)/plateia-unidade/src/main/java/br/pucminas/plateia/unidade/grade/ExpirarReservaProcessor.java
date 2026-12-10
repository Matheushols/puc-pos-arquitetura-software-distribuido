package br.pucminas.plateia.unidade.grade;

import br.pucminas.plateia.modelo.Reserva;
import com.hazelcast.map.EntryProcessor;

import java.time.Instant;
import java.util.Map;

/**
 * ATIVA to EXPIRADA once the deadline passed. Serialized with PagarReservaProcessor on the same key, so a payment
 * and the expiry sweep never both win. Returns the expired reservation, or null if nothing changed.
 */
public record ExpirarReservaProcessor(Instant agora) implements EntryProcessor<String, Reserva, Reserva> {

    @Override
    public Reserva process(Map.Entry<String, Reserva> entrada) {
        Reserva reserva = entrada.getValue();
        if (reserva == null || !reserva.ativa() || !reserva.venceu(agora)) {
            return null;
        }
        Reserva expirada = reserva.expirar();
        entrada.setValue(expirada);
        return expirada;
    }
}
