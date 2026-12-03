package br.pucminas.rango.presentation.dto;

import br.pucminas.rango.model.AtorStatus;
import br.pucminas.rango.model.StatusPedido;

import java.time.Instant;

public record HistoricoStatusResponse(StatusPedido de, StatusPedido para, AtorStatus ator, Instant em) {
}
