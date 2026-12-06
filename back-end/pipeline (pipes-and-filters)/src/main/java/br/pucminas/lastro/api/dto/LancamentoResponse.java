package br.pucminas.lastro.api.dto;

import br.pucminas.lastro.dominio.OrigemConciliacao;
import br.pucminas.lastro.dominio.StatusLancamento;
import br.pucminas.lastro.dominio.StatusTitulo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Detail of an entry with its bill and its suggestions and scores (section 14.5). */
public record LancamentoResponse(long id, LocalDate data, BigDecimal valor, String historico, String categoria,
                                 StatusLancamento status, OrigemConciliacao origem, Integer pontuacao,
                                 TituloRef titulo, List<SugestaoResponse> sugestoes) {

    public record TituloRef(long id, String descricao, String contato, BigDecimal valor, LocalDate vencimento,
                            StatusTitulo status, LocalDate dataPagamento) {
    }

    public record SugestaoResponse(int posicao, int pontuacao, TituloRef titulo) {
    }
}
