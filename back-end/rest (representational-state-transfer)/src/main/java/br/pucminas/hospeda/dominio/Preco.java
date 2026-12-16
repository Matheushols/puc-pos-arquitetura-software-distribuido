package br.pucminas.hospeda.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** RN03: the sum of the nightly rates plus the hotel's service fee, in reais with two decimal places. */
public record Preco(List<DiariaReservada> diarias, BigDecimal subtotal, BigDecimal taxaServico, BigDecimal total) {

    public static Preco de(List<DiariaReservada> diarias, BigDecimal taxaServicoPct) {
        BigDecimal subtotal = diarias.stream().map(DiariaReservada::tarifa)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        BigDecimal taxa = percentual(subtotal, taxaServicoPct);
        return new Preco(List.copyOf(diarias), subtotal, taxa, subtotal.add(taxa));
    }

    public static BigDecimal percentual(BigDecimal valor, BigDecimal pct) {
        return valor.multiply(pct).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }
}
