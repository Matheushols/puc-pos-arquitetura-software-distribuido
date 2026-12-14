package br.pucminas.chave.financeiro.dominio.eventos;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.financeiro.dominio.CobrancaId;
import org.jmolecules.event.annotation.DomainEvent;

import java.time.LocalDate;

/** Internal to Financeiro: the transfer to the owner is created in its own transaction. */
@DomainEvent
public record PagamentoRegistrado(CobrancaId cobrancaId, ContratoId contratoId, Dinheiro valorPago,
                                  LocalDate recebidoEm) {
}
