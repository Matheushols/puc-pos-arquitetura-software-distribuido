package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.pipeline.mensagens.LancamentoConciliado;
import br.pucminas.lastro.pipeline.mensagens.Rejeicao;
import br.pucminas.lastro.pipeline.nucleo.MetricasFiltro;

import java.util.List;

/** Everything one import produced, handed to the persistence port to be written at once (RN21). */
public record LoteImportacao(long importacaoId, List<LancamentoConciliado> lancamentos, List<Rejeicao> quarentena,
                             List<MetricasFiltro> metricas) {

    public LoteImportacao {
        lancamentos = List.copyOf(lancamentos);
        quarentena = List.copyOf(quarentena);
        metricas = List.copyOf(metricas);
    }

    /** What the producer emitted: the first stage of the pipeline. */
    public int lidos() {
        return metricas.isEmpty() ? 0 : metricas.getFirst().saidas();
    }

    /** Every discard that did not go to the quarantine was a duplicate (RN11). */
    public int duplicados() {
        int descartes = metricas.stream().mapToInt(MetricasFiltro::descartes).sum();
        return descartes - quarentena.size();
    }
}
