package br.pucminas.bloco.adaptadores.entrada.rest;

import br.pucminas.bloco.casosdeuso.cobranca.RespostaPagamento;
import br.pucminas.bloco.casosdeuso.cobranca.SaidaPagamento;
import br.pucminas.bloco.entidades.CobrancaId;
import br.pucminas.bloco.entidades.Dinheiro;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/** The answer to the provider's webhook. A repeated notice is accepted without effect (section 16). */
public class ApresentadorPagamentoJson extends ApresentadorJson implements SaidaPagamento {

    record PagamentoJson(String resultado, String cobranca, String unidade, String competencia, BigDecimal total,
                         LocalDate pagoEm, long diasDeAtraso, BigDecimal multa, BigDecimal juros,
                         BigDecimal valorPago, String status) {
    }

    @Override
    public void apresentar(RespostaPagamento r) {
        responder(HttpStatus.OK, new PagamentoJson("registrado", r.cobranca().toString(), r.unidade(),
                r.competencia().toString(), valor(r.total()), r.pagoEm(), r.diasDeAtraso(), valor(r.multa()),
                valor(r.juros()), valor(r.valorPago()), r.status().name()));
    }

    @Override
    public void cobrancaJaPaga(CobrancaId cobranca) {
        responder(HttpStatus.OK, Map.of("resultado", "ja-paga", "cobranca", cobranca.toString()));
    }

    @Override
    public void pagamentoDivergente(Dinheiro devido) {
        responder(Problemas.de(HttpStatus.UNPROCESSABLE_ENTITY, "pagamento-divergente",
                "O valor pago é diferente do devido na data do pagamento", Map.of("devido", valor(devido))));
    }
}
