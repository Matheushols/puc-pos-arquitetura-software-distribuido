package br.pucminas.despacha.app.api.dto;

import br.pucminas.despacha.nucleo.dominio.ModalidadeGratis;

import java.math.BigDecimal;

public record RegraFreteGratisResponse(BigDecimal valorMinimo, ModalidadeGratis modalidade, boolean ativa) {
}
