package br.pucminas.plateia.unidade.reserva;

import br.pucminas.plateia.modelo.Setor;
import br.pucminas.plateia.modelo.TipoIngresso;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/** RN10 and RN11: total = sum of the tickets + convenience fee on that sum, rounded to 2 places. */
public final class CalculadoraPreco {

    public record Preco(BigDecimal subtotal, BigDecimal taxa, BigDecimal total) {
    }

    private CalculadoraPreco() {
    }

    public static Preco calcular(Setor setor, List<TipoIngresso> tipos, BigDecimal taxaConveniencia) {
        BigDecimal subtotal = tipos.stream()
                .map(setor::preco)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal taxa = subtotal.multiply(taxaConveniencia).setScale(2, RoundingMode.HALF_UP);
        return new Preco(subtotal, taxa, subtotal.add(taxa));
    }
}
