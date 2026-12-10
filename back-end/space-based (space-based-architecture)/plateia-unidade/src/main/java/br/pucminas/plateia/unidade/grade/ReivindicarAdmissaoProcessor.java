package br.pucminas.plateia.unidade.grade;

import br.pucminas.plateia.modelo.EstadoFila;
import br.pucminas.plateia.modelo.PosicaoFila;
import com.hazelcast.map.EntryProcessor;

import java.time.Instant;
import java.util.Map;

/**
 * One admission, one reservation: ADMITIDO becomes CONCLUIDO before the seats are held, so two requests with the
 * same admission cannot both reserve. devolver puts it back when the reservation fails. Returns null if refused.
 */
public record ReivindicarAdmissaoProcessor(Instant agora, boolean devolver)
        implements EntryProcessor<String, PosicaoFila, PosicaoFila> {

    @Override
    public PosicaoFila process(Map.Entry<String, PosicaoFila> entrada) {
        PosicaoFila posicao = entrada.getValue();
        if (posicao == null) {
            return null;
        }
        EstadoFila esperado = devolver ? EstadoFila.CONCLUIDO : EstadoFila.ADMITIDO;
        if (posicao.estado() != esperado || !agora.isBefore(posicao.admitidoAte())) {
            return null;
        }
        PosicaoFila nova = posicao.comEstado(devolver ? EstadoFila.ADMITIDO : EstadoFila.CONCLUIDO);
        entrada.setValue(nova);
        return nova;
    }
}
