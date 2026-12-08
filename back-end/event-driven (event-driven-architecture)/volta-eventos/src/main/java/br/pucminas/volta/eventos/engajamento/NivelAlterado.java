package br.pucminas.volta.eventos.engajamento;

import br.pucminas.volta.eventos.Evento;

import java.math.BigDecimal;
import java.util.UUID;

/** The level of the user changed with the confirmed total of the last 12 months (RN13). */
public record NivelAlterado(UUID usuarioId, Nivel anterior, Nivel novo, BigDecimal multiplicador, BigDecimal totalDozeMeses) implements Evento {

    @Override
    public UUID chave() {
        return usuarioId;
    }
}
