package br.pucminas.bloco.casosdeuso.reserva;

import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.entidades.ReservaId;

public record PedidoCancelamento(Solicitante solicitante, ReservaId reserva) {
}
