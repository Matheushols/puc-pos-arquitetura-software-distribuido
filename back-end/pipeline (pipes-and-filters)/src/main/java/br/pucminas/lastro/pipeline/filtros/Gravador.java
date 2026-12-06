package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.pipeline.mensagens.LancamentoConciliado;
import br.pucminas.lastro.pipeline.mensagens.Rejeicao;
import br.pucminas.lastro.pipeline.nucleo.Consumidor;
import br.pucminas.lastro.pipeline.nucleo.MetricasFiltro;

import java.util.ArrayList;
import java.util.List;

/**
 * Consumer at the end of the main flow. It keeps the decisions in memory and writes them through
 * the port only after the whole pipeline ends well, together with the quarantine and the metrics,
 * so a failure in any stage leaves nothing written (RN21).
 */
public final class Gravador implements Consumidor<LancamentoConciliado> {

    private final long importacaoId;
    private final PortaGravacao porta;
    private final List<LancamentoConciliado> recebidos = new ArrayList<>();

    public Gravador(long importacaoId, PortaGravacao porta) {
        this.importacaoId = importacaoId;
        this.porta = porta;
    }

    @Override
    public void consumir(LancamentoConciliado lancamento) {
        recebidos.add(lancamento);
    }

    /** Called by the executor once every stage reached the end of the stream. */
    public void confirmar(List<Rejeicao> quarentena, List<MetricasFiltro> metricas) {
        porta.gravar(new LoteImportacao(importacaoId, recebidos, quarentena, metricas));
    }
}
