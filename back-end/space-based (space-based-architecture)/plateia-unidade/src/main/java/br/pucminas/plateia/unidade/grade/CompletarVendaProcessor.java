package br.pucminas.plateia.unidade.grade;

import br.pucminas.plateia.modelo.ItemReserva;
import br.pucminas.plateia.modelo.Reserva;
import com.hazelcast.map.EntryProcessor;

import java.util.List;
import java.util.Map;

/** Records the sold seats and the ticket codes in a paid reservation. A completed sale is never overwritten. */
public record CompletarVendaProcessor(List<ItemReserva> itens, List<String> codigos)
        implements EntryProcessor<String, Reserva, Reserva> {

    @Override
    public Reserva process(Map.Entry<String, Reserva> entrada) {
        Reserva reserva = entrada.getValue();
        if (reserva == null || !reserva.ingressos().isEmpty()) {
            return reserva;
        }
        Reserva completa = reserva.pagar(reserva.idPagamento(), itens, codigos);
        entrada.setValue(completa);
        return completa;
    }
}
