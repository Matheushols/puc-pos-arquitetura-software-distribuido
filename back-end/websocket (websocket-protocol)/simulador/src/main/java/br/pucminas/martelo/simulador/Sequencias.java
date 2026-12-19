package br.pucminas.martelo.simulador;

import java.util.HashMap;
import java.util.Map;

/** Section 8.4, the client side of the sequence: what to do with each event, per lot. */
final class Sequencias {

    enum Decisao {
        ENTREGAR, IGNORAR_REPETIDA, PEDIR_RECUPERACAO
    }

    private final Map<Integer, Long> ultimas = new HashMap<>();

    synchronized Decisao receber(int lote, long seq) {
        long ultima = ultimas.getOrDefault(lote, 0L);
        if (seq <= ultima) {
            return Decisao.IGNORAR_REPETIDA;
        }
        if (seq > ultima + 1) {
            return Decisao.PEDIR_RECUPERACAO;
        }
        ultimas.put(lote, seq);
        return Decisao.ENTREGAR;
    }

    /** ESTADO_LOTE is the truth: whatever came before it no longer matters. */
    synchronized void estado(int lote, long seq) {
        ultimas.put(lote, seq);
    }

    synchronized Map<Integer, Long> ultimas() {
        return Map.copyOf(ultimas);
    }
}
