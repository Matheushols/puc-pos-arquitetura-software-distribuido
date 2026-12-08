package br.pucminas.pulso.aulas.negocio;

import br.pucminas.pulso.aulas.dominio.Aula;
import br.pucminas.pulso.aulas.dominio.Reserva;
import br.pucminas.pulso.aulas.negocio.erros.FilaCheiaException;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * RN08 to RN10: spots, the waiting list and its automatic promotion. Pure Java, no Spring and no database:
 * it works on the reservations of one class, already loaded and locked by the caller.
 */
public class ServicoFila {

    static final int TAMANHO_MAXIMO_DA_FILA = 10;
    static final Duration CANCELAMENTO_SEM_FALTA_ATE = Duration.ofHours(2);
    static final Duration PROMOCAO_ATE = Duration.ofMinutes(30);

    /** A free spot is taken, even when there is a queue: after the promotion limit the spot is for whoever comes (RN10). */
    public Lugar lugarPara(Aula aula, List<Reserva> daAula) {
        if (confirmadas(daAula) < aula.getCapacidade()) {
            return Lugar.vaga();
        }
        List<Reserva> fila = fila(daAula);
        if (fila.size() >= TAMANHO_MAXIMO_DA_FILA) {
            throw new FilaCheiaException("A fila de espera já tem %d pessoas.".formatted(TAMANHO_MAXIMO_DA_FILA));
        }
        return Lugar.fila(fila.size() + 1);
    }

    /**
     * RN09: free up to 2 hours before the start; later it counts as an absence.
     * RN10: a spot that opens up to 30 minutes before the start goes to the first in line.
     */
    public ResultadoCancelamento cancelar(Reserva reserva, Aula aula, List<Reserva> daAula, Instant agora) {
        boolean liberaVaga = reserva.confirmada();
        boolean contaFalta = liberaVaga && agora.isAfter(aula.getInicio().minus(CANCELAMENTO_SEM_FALTA_ATE));
        reserva.cancelar(agora, contaFalta);
        Optional<Reserva> promovida = Optional.empty();
        if (liberaVaga && !agora.isAfter(aula.getInicio().minus(PROMOCAO_ATE))) {
            promovida = fila(daAula).stream().findFirst();
            promovida.ifPresent(Reserva::promover);
        }
        renumerar(daAula);
        return new ResultadoCancelamento(reserva, contaFalta, promovida);
    }

    private static void renumerar(List<Reserva> daAula) {
        List<Reserva> fila = fila(daAula);
        for (int posicao = 1; posicao <= fila.size(); posicao++) {
            fila.get(posicao - 1).moverParaPosicao(posicao);
        }
    }

    private static long confirmadas(List<Reserva> daAula) {
        return daAula.stream().filter(Reserva::confirmada).count();
    }

    /** Waiting list in arrival order: the position kept so far, then the reservation time. */
    private static List<Reserva> fila(List<Reserva> daAula) {
        return daAula.stream()
                .filter(Reserva::naFila)
                .sorted(Comparator.comparing(Reserva::getPosicaoFila).thenComparing(Reserva::getCriadaEm))
                .toList();
    }
}
