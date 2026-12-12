package br.pucminas.trilha.aprendizado.dominio;

/**
 * Where the student is in one lesson. {@code segundosAssistidos} only grows with watched seconds (RN07), never with
 * seeks, and is limited to the duration when it counts for the percentage.
 */
public record ProgressoDaAula(String aulaId, int ultimaPosicao, int segundosAssistidos, boolean concluida) {

    public static ProgressoDaAula inicio(String aulaId) {
        return new ProgressoDaAula(aulaId, 0, 0, false);
    }

    /** The new state after the player reported {@code posicao}. A concluded lesson stays concluded. */
    public ProgressoDaAula avancar(int posicao, int duracaoSegundos) {
        int limitada = Math.max(0, Math.min(posicao, duracaoSegundos));
        int assistidos = Math.min(duracaoSegundos,
                segundosAssistidos + RegrasDoProgresso.segundosAssistidos(ultimaPosicao, limitada));
        return new ProgressoDaAula(aulaId, limitada, assistidos,
                concluida || RegrasDoProgresso.aulaConcluida(limitada, duracaoSegundos));
    }

    public int assistidosLimitados(int duracaoSegundos) {
        return concluida ? duracaoSegundos : Math.min(segundosAssistidos, duracaoSegundos);
    }
}
