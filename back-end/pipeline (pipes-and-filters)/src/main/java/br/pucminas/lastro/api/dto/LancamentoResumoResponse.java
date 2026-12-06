package br.pucminas.lastro.api.dto;

import br.pucminas.lastro.dominio.OrigemConciliacao;
import br.pucminas.lastro.dominio.StatusLancamento;

import java.math.BigDecimal;
import java.time.LocalDate;

public record LancamentoResumoResponse(long id, LocalDate data, BigDecimal valor, String historico,
                                       String categoria, StatusLancamento status, OrigemConciliacao origem,
                                       Long tituloId) {
}
