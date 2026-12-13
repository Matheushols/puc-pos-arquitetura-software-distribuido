package br.pucminas.plantao.modelo.servicos;

import br.pucminas.plantao.modelo.dados.Situacao;
import br.pucminas.plantao.modelo.entidades.Atendimento;
import br.pucminas.plantao.modelo.entidades.Cor;
import br.pucminas.plantao.modelo.entidades.StatusAtendimento;

import java.time.Instant;

/**
 * RN04 to RN06, in plain Java. Time is counted in whole minutes in the current colour: attention from the
 * configured percentage of the target (80%), out of time once past the target.
 */
public final class PoliticaTempoAlvo {

    public static final PoliticaTempoAlvo PADRAO = new PoliticaTempoAlvo(80);

    private final int percentualAtencao;

    public PoliticaTempoAlvo(int percentualAtencao) {
        this.percentualAtencao = percentualAtencao;
    }

    /** Percentage of the target already used. Red has no target in the queue and counts as fully used. */
    public int percentualDoAlvo(Cor cor, long minutosNaCor) {
        int alvo = cor.tempoAlvoMin();
        return alvo == 0 ? 100 : (int) (minutosNaCor * 100 / alvo);
    }

    public Situacao situacao(int percentualDoAlvo) {
        if (percentualDoAlvo > 100) {
            return Situacao.FORA_DO_PRAZO;
        }
        return percentualDoAlvo >= percentualAtencao ? Situacao.ATENCAO : Situacao.NO_PRAZO;
    }

    public Situacao situacao(Cor cor, long minutosNaCor) {
        return situacao(percentualDoAlvo(cor, minutosNaCor));
    }

    public Situacao situacao(Atendimento atendimento, Instant agora) {
        return situacao(atendimento.getCor(), atendimento.minutosNaCor(agora));
    }

    /**
     * RN06: a waiting patient past the target needs a new assessment, unless the nurse already reassessed them
     * after the target was crossed.
     */
    public boolean precisaReavaliar(Atendimento atendimento, Instant agora) {
        if (atendimento.getStatus() != StatusAtendimento.AGUARDANDO || !atendimento.foraDoTempoAlvo(agora)) {
            return false;
        }
        Instant reavaliadoEm = atendimento.getReavaliadoEm();
        return reavaliadoEm == null || reavaliadoEm.isBefore(atendimento.estouroDoTempoAlvo());
    }
}
