package br.pucminas.garagem.vendedores.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** @param nota average from 1 to 5 with one decimal place, null when there are no ratings */
public record Reputacao(Double nota, int totalAvaliacoes) {

    public static final Reputacao SEM_AVALIACOES = new Reputacao(null, 0);

    public static Reputacao de(long soma, int total) {
        if (total == 0) {
            return SEM_AVALIACOES;
        }
        double media = BigDecimal.valueOf(soma).divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP)
                .doubleValue();
        return new Reputacao(media, total);
    }
}
