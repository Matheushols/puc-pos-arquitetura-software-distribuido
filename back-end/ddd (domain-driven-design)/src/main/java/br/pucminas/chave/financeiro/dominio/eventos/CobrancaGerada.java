package br.pucminas.chave.financeiro.dominio.eventos;

import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.financeiro.dominio.CobrancaId;
import org.jmolecules.event.annotation.DomainEvent;

import java.time.LocalDate;

/** Internal to Financeiro: the tenant is told by e-mail. */
@DomainEvent
public record CobrancaGerada(CobrancaId cobrancaId, ContratoId contratoId, String descricao, Dinheiro valor,
                             LocalDate vencimento) {
}
