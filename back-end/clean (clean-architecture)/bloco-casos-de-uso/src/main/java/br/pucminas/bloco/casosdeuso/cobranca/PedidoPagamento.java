package br.pucminas.bloco.casosdeuso.cobranca;

import br.pucminas.bloco.entidades.Dinheiro;

import java.time.LocalDate;

/** RF05: the provider says a boleto was paid. The adapter has already checked the provider's signature. */
public record PedidoPagamento(String nossoNumero, LocalDate pagoEm, Dinheiro valor) {
}
