package br.pucminas.plateia.unidade.grade;

import br.pucminas.plateia.modelo.EstadoFila;
import br.pucminas.plateia.modelo.PosicaoFila;
import com.hazelcast.map.EntryProcessor;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/**
 * Applies the turns of the waiting room lazily, when the person asks: AGUARDANDO becomes ADMITIDO once the position
 * was reached (RN02), and ADMITIDO becomes PERDEU_A_VEZ after the window without a reservation (RN03).
 */
public record AtualizarPosicaoProcessor(long admitidosAte, Instant agora, Duration janela)
        implements EntryProcessor<String, PosicaoFila, PosicaoFila> {

    @Override
    public PosicaoFila process(Map.Entry<String, PosicaoFila> entrada) {
        PosicaoFila posicao = entrada.getValue();
        if (posicao == null) {
            return null;
        }
        PosicaoFila nova = posicao;
        if (posicao.estado() == EstadoFila.AGUARDANDO && posicao.posicao() <= admitidosAte) {
            nova = posicao.admitir(agora.plus(janela));
        } else if (posicao.estado() == EstadoFila.ADMITIDO && !agora.isBefore(posicao.admitidoAte())) {
            nova = posicao.comEstado(EstadoFila.PERDEU_A_VEZ);
        }
        if (nova != posicao) {
            entrada.setValue(nova);
        }
        return nova;
    }
}
