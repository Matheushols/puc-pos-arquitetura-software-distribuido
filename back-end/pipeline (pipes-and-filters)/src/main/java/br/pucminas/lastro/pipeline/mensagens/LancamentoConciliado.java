package br.pucminas.lastro.pipeline.mensagens;

import br.pucminas.lastro.dominio.OrigemConciliacao;
import br.pucminas.lastro.dominio.StatusLancamento;

import java.util.List;

/**
 * The reconciler's decision for one entry (RN17).
 *
 * @param origem     AUTOMATICA when reconciled, REGRA when recorded without a bill, null otherwise
 * @param escolhido  the bill reconciled automatically; null for the other outcomes
 * @param candidatos up to 3 candidates, best score first
 * @param categoria  final category: the bill's when reconciled (RN14), the rule's otherwise
 */
public record LancamentoConciliado(LancamentoCategorizado categorizado, StatusLancamento status,
                                   OrigemConciliacao origem, Candidato escolhido, List<Candidato> candidatos,
                                   String categoria) {

    public LancamentoConciliado {
        candidatos = List.copyOf(candidatos);
    }

    public LancamentoNormalizado lancamento() {
        return categorizado.lancamento();
    }

    /** RN20: the chosen bill was settled by someone else, so the entry becomes a suggestion. */
    public LancamentoConciliado rebaixadoParaSugestao() {
        return new LancamentoConciliado(categorizado, StatusLancamento.SUGESTAO, null, null, candidatos,
                categorizado.categoria());
    }
}
