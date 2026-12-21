package br.pucminas.largada.cronometragem.regras;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** RN06 and RN08, without a database: a function of the gun, the checkpoints and the passages of one runner. */
public final class CalculoDeTempos {

    private CalculoDeTempos() {
    }

    /**
     * @param tiro       the gun, from which the gross time counts
     * @param pontos     the checkpoints of the race; the first is the start mat and the last the finish
     * @param passagens  the instant of each checkpoint the runner passed
     * @param aceito     the organizer accepted a runner who was in "verificar"
     */
    public static Tempos calcular(Instant tiro, List<Ponto> pontos, Map<String, Instant> passagens, boolean aceito) {
        List<Ponto> ordem = pontos.stream().sorted(Comparator.comparingInt(Ponto::ordem)).toList();
        Instant largada = passagens.get(ordem.getFirst().codigo());
        Instant chegada = passagens.get(ordem.getLast().codigo());
        if (chegada == null) {
            return new Tempos(null, null, StatusResultado.EM_PROVA, null);
        }
        Duration bruto = Duration.between(tiro, chegada);
        // Without the start mat, the net time is the gross one: the runner never had less.
        Duration liquido = largada == null ? bruto : Duration.between(largada, chegada);
        String problema = problemaDoPercurso(ordem, passagens);
        if (problema != null && !aceito) {
            return new Tempos(bruto, liquido, StatusResultado.VERIFICAR, problema);
        }
        return new Tempos(bruto, liquido, StatusResultado.EXTRAOFICIAL, null);
    }

    /** RN08: every checkpoint, in order. */
    private static String problemaDoPercurso(List<Ponto> ordem, Map<String, Instant> passagens) {
        Instant anterior = null;
        for (Ponto ponto : ordem) {
            Instant instante = passagens.get(ponto.codigo());
            if (instante == null) {
                return "sem passagem em " + ponto.codigo();
            }
            if (anterior != null && !instante.isAfter(anterior)) {
                return "passagem fora de ordem em " + ponto.codigo();
            }
            anterior = instante;
        }
        return null;
    }
}
