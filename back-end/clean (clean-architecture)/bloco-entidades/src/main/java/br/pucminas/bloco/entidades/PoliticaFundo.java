package br.pucminas.bloco.entidades;

import java.math.BigDecimal;
import java.util.Objects;

/** RN02: the reserve fund is a percentage of the ordinary expenses, set by the convention. */
public record PoliticaFundo(BigDecimal percentual) {

    public PoliticaFundo {
        Objects.requireNonNull(percentual, "percentual");
        if (percentual.signum() < 0) throw new IllegalArgumentException("percentual do fundo negativo");
    }

    public Dinheiro calcular(Dinheiro despesasOrdinarias) {
        return despesasOrdinarias.percentual(percentual).arredondado();
    }
}
