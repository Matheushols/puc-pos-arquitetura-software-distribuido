package br.pucminas.volta.eventos.engajamento;

import br.pucminas.volta.eventos.Evento;

import java.math.BigDecimal;
import java.util.UUID;

/** The first confirmed purchase of an invited user earned the referral bonus (RN14). Keyed by the invited user. */
public record BonusIndicacaoConcedido(UUID indicadorId, UUID indicadoId, BigDecimal valorIndicador,
                                      BigDecimal valorIndicado, UUID compraId) implements Evento {

    @Override
    public UUID chave() {
        return indicadoId;
    }
}
