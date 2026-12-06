package br.pucminas.lastro.api.mapper;

import br.pucminas.lastro.api.dto.ImportacaoAceitaResponse;
import br.pucminas.lastro.api.dto.ImportacaoResponse;
import br.pucminas.lastro.api.dto.ItemQuarentenaResponse;
import br.pucminas.lastro.aplicacao.ImportacaoDetalhada;
import br.pucminas.lastro.dominio.Importacao;
import br.pucminas.lastro.dominio.ItemQuarentena;
import br.pucminas.lastro.dominio.MetricaFiltro;
import br.pucminas.lastro.dominio.ResumoImportacao;

public final class ImportacaoMapper {

    private ImportacaoMapper() {
    }

    public static ImportacaoAceitaResponse paraAceita(Importacao importacao) {
        return new ImportacaoAceitaResponse(importacao.getId(), importacao.getStatus());
    }

    public static ImportacaoResponse paraResponse(ImportacaoDetalhada detalhada) {
        Importacao importacao = detalhada.importacao();
        return new ImportacaoResponse(importacao.getId(),
                new ImportacaoResponse.ContaRef(detalhada.contaId(), detalhada.apelidoConta()),
                importacao.getNomeArquivo(), importacao.getFormato(), importacao.getStatus(),
                importacao.getFiltroQueFalhou(),
                new ImportacaoResponse.Periodo(importacao.getPeriodoDe(), importacao.getPeriodoAte()),
                resumo(importacao.getResumo()),
                detalhada.metricas().stream().map(ImportacaoMapper::metrica).toList(),
                importacao.getIniciadaEm(), importacao.getConcluidaEm());
    }

    public static ItemQuarentenaResponse paraResponse(ItemQuarentena item) {
        return new ItemQuarentenaResponse(item.getLinha(), item.getConteudoOriginal(), item.getMotivo());
    }

    private static ImportacaoResponse.Resumo resumo(ResumoImportacao resumo) {
        return resumo == null ? null : new ImportacaoResponse.Resumo(resumo.lidos(), resumo.quarentena(),
                resumo.duplicados(), resumo.conciliadosAutomaticamente(), resumo.registradosSemTitulo(),
                resumo.sugestoes(), resumo.pendentes());
    }

    private static ImportacaoResponse.Metrica metrica(MetricaFiltro metrica) {
        return new ImportacaoResponse.Metrica(metrica.getOrdem(), metrica.getFiltro(), metrica.getEntradas(),
                metrica.getSaidas(), metrica.getDescartes(), metrica.getDuracaoMs());
    }
}
