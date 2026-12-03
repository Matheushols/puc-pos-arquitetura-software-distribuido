package br.pucminas.rango.presentation.dto;

import br.pucminas.rango.model.TipoCupom;

import java.math.BigDecimal;
import java.time.Instant;

public record CupomResponse(
        String codigo,
        TipoCupom tipo,
        BigDecimal valor,
        BigDecimal valorMaximoDesconto,
        BigDecimal pedidoMinimo,
        Instant validoAte,
        int limiteUsos,
        int usosRealizados,
        boolean ativo) {
}
