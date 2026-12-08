package br.pucminas.volta.eventos.carteira;

import br.pucminas.volta.eventos.Evento;

import java.math.BigDecimal;
import java.util.UUID;

/** The balance changed. {@code versao} grows with every entry of the statement. */
public record SaldoAtualizado(UUID usuarioId, BigDecimal disponivel, BigDecimal pendente, long versao) implements Evento {

    @Override
    public UUID chave() {
        return usuarioId;
    }
}
