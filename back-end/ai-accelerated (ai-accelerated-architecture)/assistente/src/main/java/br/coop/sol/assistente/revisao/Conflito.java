package br.coop.sol.assistente.revisao;

import br.coop.sol.assistente.perguntas.Fonte;

import java.util.List;

/** Third check: what the model says, kept only when it points to an accepted decision that was really sent. */
public record Conflito(Situacao situacao, String explicacao, String adrContrariada, boolean adrContrariadaCitada,
                       List<Fonte> fontes) {

    public enum Situacao { CONTRADIZ, SEM_CONFLITO, INCONCLUSIVO }

    static Conflito inconclusivo() {
        return new Conflito(Situacao.INCONCLUSIVO,
                "O modelo não apontou uma fonte válida. Compare a proposta com as ADRs aceitas.", null, false, List.of());
    }
}
