package br.pucminas.rango.business.comando;

import br.pucminas.rango.model.TipoCupom;

import java.math.BigDecimal;
import java.time.Instant;

public record NovoCupom(
        String codigo,
        TipoCupom tipo,
        BigDecimal valor,
        BigDecimal valorMaximoDesconto,
        BigDecimal pedidoMinimo,
        Instant validoAte,
        int limiteUsos) {
}
