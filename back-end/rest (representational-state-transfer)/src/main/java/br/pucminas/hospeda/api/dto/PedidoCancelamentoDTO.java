package br.pucminas.hospeda.api.dto;

import jakarta.validation.constraints.Size;

public record PedidoCancelamentoDTO(@Size(max = 200) String motivo) {
}
