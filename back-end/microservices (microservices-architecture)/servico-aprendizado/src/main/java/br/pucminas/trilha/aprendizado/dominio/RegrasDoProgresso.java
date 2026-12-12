package br.pucminas.trilha.aprendizado.dominio;

/** RN07 and RN09 as pure functions, in whole seconds: no floating point decides a conclusion. */
public final class RegrasDoProgresso {

    /** The player sends the position every 15 s; a bigger jump forward is a seek, not watching. */
    public static final int MAIOR_AVANCO_ASSISTIDO = 30;
    /** RN13: from this percentage on the student may review the course. */
    public static final int PERCENTUAL_PARA_AVALIAR = 30;

    private RegrasDoProgresso() {
    }

    /** RN07: at least 90% of the duration. 756 of 840 s is exactly 90%; 755 is not (T01, T02). */
    public static boolean aulaConcluida(int posicaoSegundos, int duracaoSegundos) {
        return (long) posicaoSegundos * 10 >= (long) duracaoSegundos * 9;
    }

    /** How much of the jump from the last position counts as watched: going back or seeking forward count nothing. */
    public static int segundosAssistidos(int ultimaPosicao, int novaPosicao) {
        int avanco = novaPosicao - ultimaPosicao;
        return avanco > 0 && avanco <= MAIOR_AVANCO_ASSISTIDO ? avanco : 0;
    }

    /**
     * RN09: in a month, the seconds of a lesson that count for the payout never pass its duration.
     *
     * @param jaContadosNoMes seconds of this student in this lesson already counted this month
     */
    public static int segundosParaRepasse(int assistidos, int jaContadosNoMes, int duracaoSegundos) {
        return Math.max(0, Math.min(assistidos, duracaoSegundos - jaContadosNoMes));
    }

    /** Percentage of the course watched, each lesson counted at most up to its duration, with one decimal place. */
    public static double percentual(long segundosAssistidosLimitados, long duracaoTotalSegundos) {
        if (duracaoTotalSegundos <= 0) {
            return 0;
        }
        long decimos = Math.min(1000, segundosAssistidosLimitados * 1000 / duracaoTotalSegundos);
        return decimos / 10.0;
    }
}
