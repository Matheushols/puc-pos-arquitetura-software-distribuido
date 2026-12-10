package br.pucminas.plateia.unidade.reserva;

import br.pucminas.plateia.modelo.Setor;
import br.pucminas.plateia.modelo.TipoSetor;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static br.pucminas.plateia.modelo.TipoIngresso.INTEIRA;
import static br.pucminas.plateia.modelo.TipoIngresso.MEIA;
import static org.assertj.core.api.Assertions.assertThat;

class CalculadoraPrecoTest {

    private static final BigDecimal DEZ_POR_CENTO = new BigDecimal("0.10");

    @Test
    void t01_umaInteiraEUmaMeiaNaCadeiraInferior() {
        Setor cadeiraInferior = new Setor("CI", "s", "Cadeira Inferior", TipoSetor.NUMERADO, new BigDecimal("520.00"),
                15_000, List.of());

        CalculadoraPreco.Preco preco = CalculadoraPreco.calcular(cadeiraInferior, List.of(INTEIRA, MEIA), DEZ_POR_CENTO);

        assertThat(preco.subtotal()).isEqualByComparingTo("780.00");
        assertThat(preco.taxa()).isEqualByComparingTo("78.00");
        assertThat(preco.total()).isEqualByComparingTo("858.00");
    }

    @Test
    void t02_quatroInteirasNaPista() {
        Setor pista = new Setor("PISTA", "s", "Pista", TipoSetor.PISTA, new BigDecimal("380.00"), 30_000, List.of());

        CalculadoraPreco.Preco preco = CalculadoraPreco.calcular(pista,
                List.of(INTEIRA, INTEIRA, INTEIRA, INTEIRA), DEZ_POR_CENTO);

        assertThat(preco.subtotal()).isEqualByComparingTo("1520.00");
        assertThat(preco.taxa()).isEqualByComparingTo("152.00");
        assertThat(preco.total()).isEqualByComparingTo("1672.00");
    }

    @Test
    void arredondaATaxaParaDuasCasas() {
        Setor setor = new Setor("X", "s", "X", TipoSetor.PISTA, new BigDecimal("145.55"), 10, List.of());

        CalculadoraPreco.Preco preco = CalculadoraPreco.calcular(setor, List.of(MEIA), DEZ_POR_CENTO);

        assertThat(preco.subtotal()).isEqualByComparingTo("72.78");
        assertThat(preco.taxa()).isEqualByComparingTo("7.28");
        assertThat(preco.total()).isEqualByComparingTo("80.06");
    }
}
