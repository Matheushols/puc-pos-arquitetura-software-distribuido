package br.pucminas.volta.engajamento.aplicacao;

/** Section 11: without Redis the ranking is unavailable (503); it is informative only. */
public class RankingIndisponivelException extends RuntimeException {

    public RankingIndisponivelException() {
        super("O ranking está indisponível no momento. Tente de novo em instantes.");
    }
}
