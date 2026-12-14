package br.pucminas.chave.linguagem.locacao;

import br.pucminas.chave.comum.AnuncioId;
import br.pucminas.chave.comum.ContratoId;
import br.pucminas.chave.comum.Dinheiro;
import br.pucminas.chave.comum.PessoaId;
import org.jmolecules.event.annotation.DomainEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Every party signed: the lease is in force. Anúncios, Financeiro and Vistorias react, each in its own
 * transaction.
 */
@DomainEvent
public record ContratoAssinado(
        ContratoId contratoId,
        AnuncioId anuncioId,
        PessoaId proprietario,
        PessoaId inquilino,
        LocalDate inicio,
        LocalDate fim,
        Dinheiro aluguel,
        int diaVencimento,
        BigDecimal multaAtrasoPct,
        BigDecimal jurosMesPct,
        String garantia,
        Dinheiro caucao,
        Instant assinadoEm) {
}
