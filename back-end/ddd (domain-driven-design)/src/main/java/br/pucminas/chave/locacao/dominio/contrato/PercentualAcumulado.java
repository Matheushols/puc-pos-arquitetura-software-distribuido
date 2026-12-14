package br.pucminas.chave.locacao.dominio.contrato;

import org.jmolecules.ddd.annotation.ValueObject;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Objects;

/** The index accumulated over 12 months, in percent with two decimals: 4.50 means 4,50%. */
@ValueObject
public record PercentualAcumulado(BigDecimal valor) {

    public PercentualAcumulado {
        Objects.requireNonNull(valor, "valor");
        valor = valor.setScale(2, RoundingMode.HALF_UP);
    }

    public static PercentualAcumulado de(String valor) {
        return new PercentualAcumulado(new BigDecimal(valor));
    }

    /** 4.50% becomes 0.045. */
    public BigDecimal comoFracao() {
        return valor.divide(BigDecimal.valueOf(100), MathContext.DECIMAL64);
    }
}
