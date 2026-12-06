package br.pucminas.lastro.api.dto;

import br.pucminas.lastro.dominio.FormatoExtrato;
import br.pucminas.lastro.dominio.StatusImportacao;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Section 14.4. The summary is null while the import is still running or when it failed. */
public record ImportacaoResponse(long id, ContaRef conta, String arquivo, FormatoExtrato formato,
                                 StatusImportacao status, String filtroQueFalhou, Periodo periodo, Resumo resumo,
                                 List<Metrica> metricas, Instant iniciadaEm, Instant concluidaEm) {

    public record ContaRef(long id, String apelido) {
    }

    public record Periodo(LocalDate de, LocalDate ate) {
    }

    public record Resumo(int lidos, int quarentena, int duplicados, int conciliadosAutomaticamente,
                         int registradosSemTitulo, int sugestoes, int pendentes) {
    }

    public record Metrica(int ordem, String filtro, int entradas, int saidas, int descartes, long duracaoMs) {
    }
}
