package br.pucminas.pulso.financeiro.api.dto;

import br.pucminas.pulso.financeiro.dominio.OrigemPagamento;
import br.pucminas.pulso.financeiro.dominio.Pagamento;
import br.pucminas.pulso.financeiro.negocio.ResultadoPagamento;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PagamentoResponse(Long id, Long mensalidadeId, LocalDate pagoEm, BigDecimal valorPrincipal,
                                BigDecimal multa, BigDecimal juros, BigDecimal total, OrigemPagamento origem,
                                String idExterno, boolean repetido) {

    public static PagamentoResponse de(ResultadoPagamento resultado) {
        Pagamento pagamento = resultado.pagamento();
        return new PagamentoResponse(pagamento.getId(), pagamento.getMensalidadeId(), pagamento.getPagoEm(),
                pagamento.getValorPrincipal(), pagamento.getMulta(), pagamento.getJuros(), pagamento.getTotal(),
                pagamento.getOrigem(), pagamento.getIdExterno(), resultado.repetido());
    }
}
