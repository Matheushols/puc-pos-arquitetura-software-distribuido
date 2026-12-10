package br.pucminas.plateia.unidade.grade;

import br.pucminas.plateia.modelo.EstadoReserva;
import br.pucminas.plateia.modelo.Reserva;
import com.hazelcast.map.EntryProcessor;

import java.io.Serializable;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** RN12: a payment only wins if it arrives before the deadline, decided on the partition that owns the reservation. */
public record PagarReservaProcessor(String idPagamento, Instant agora)
        implements EntryProcessor<String, Reserva, PagarReservaProcessor.Resultado> {

    public enum Situacao { PAGA_AGORA, JA_PAGA, PAGA_POR_OUTRO, VENCIDA, INEXISTENTE }

    public record Resultado(Situacao situacao, Reserva reserva) implements Serializable {
    }

    @Override
    public Resultado process(Map.Entry<String, Reserva> entrada) {
        Reserva reserva = entrada.getValue();
        if (reserva == null) {
            return new Resultado(Situacao.INEXISTENTE, null);
        }
        if (reserva.estado() == EstadoReserva.PAGA) {
            boolean mesmoPagamento = idPagamento.equals(reserva.idPagamento());
            return new Resultado(mesmoPagamento ? Situacao.JA_PAGA : Situacao.PAGA_POR_OUTRO, reserva);
        }
        if (!reserva.ativa() || reserva.venceu(agora)) {
            return new Resultado(Situacao.VENCIDA, reserva);
        }
        Reserva paga = reserva.pagar(idPagamento, reserva.itens(), List.of());
        entrada.setValue(paga);
        return new Resultado(Situacao.PAGA_AGORA, paga);
    }
}
