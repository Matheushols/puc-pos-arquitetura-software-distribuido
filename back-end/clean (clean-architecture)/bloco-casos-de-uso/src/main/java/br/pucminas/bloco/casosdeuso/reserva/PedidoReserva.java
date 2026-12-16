package br.pucminas.bloco.casosdeuso.reserva;

import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.entidades.AreaComum;
import br.pucminas.bloco.entidades.UnidadeId;

import java.time.LocalDate;

public record PedidoReserva(Solicitante solicitante, UnidadeId unidade, AreaComum area, LocalDate dia) {
}
