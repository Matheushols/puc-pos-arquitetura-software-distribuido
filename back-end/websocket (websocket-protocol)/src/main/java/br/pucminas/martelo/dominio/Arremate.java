package br.pucminas.martelo.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

public record Arremate(UUID compradorId, BigDecimal valorPorCabeca, BigDecimal totalLote, BigDecimal comissao) {

    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    /** RN01 and RN12: the bid is per head, and the commission is charged over the whole lot. */
    public static Arremate calcular(UUID compradorId, BigDecimal valorPorCabeca, int cabecas,
                                    BigDecimal comissaoPercentual) {
        BigDecimal total = valorPorCabeca.multiply(BigDecimal.valueOf(cabecas));
        BigDecimal comissao = total.multiply(comissaoPercentual).divide(CEM, 2, RoundingMode.HALF_UP);
        return new Arremate(compradorId, valorPorCabeca, total, comissao);
    }

    public BigDecimal totalComprador() {
        return totalLote.add(comissao);
    }
}
