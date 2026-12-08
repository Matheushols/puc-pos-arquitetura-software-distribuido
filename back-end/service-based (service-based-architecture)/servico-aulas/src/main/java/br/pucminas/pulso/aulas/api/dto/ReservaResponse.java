package br.pucminas.pulso.aulas.api.dto;

import br.pucminas.pulso.aulas.dominio.Reserva;
import br.pucminas.pulso.aulas.dominio.StatusReserva;

import java.time.Instant;

public record ReservaResponse(Long id, Long aulaId, Long alunoId, StatusReserva status, Integer posicaoFila,
                              Instant criadaEm, Instant canceladaEm) {

    public static ReservaResponse de(Reserva reserva) {
        return new ReservaResponse(reserva.getId(), reserva.getAulaId(), reserva.getAlunoId(), reserva.getStatus(),
                reserva.getPosicaoFila(), reserva.getCriadaEm(), reserva.getCanceladaEm());
    }
}
