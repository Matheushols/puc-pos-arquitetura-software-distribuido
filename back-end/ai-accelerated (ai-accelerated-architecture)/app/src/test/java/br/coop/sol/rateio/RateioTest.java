package br.coop.sol.rateio;

import br.coop.sol.plataforma.erros.RegraViolada;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RateioTest {

    private static final BigDecimal GERACAO_DE_JANAUBA = new BigDecimal("240900");

    @Test
    void t01ListaQueSoma100VirgulaZeroUmEhRecusada() {
        assertThatThrownBy(() -> lista("60.00", "40.01").validar())
                .isInstanceOfSatisfying(RegraViolada.class,
                        erro -> assertThat(erro.tipo()).isEqualTo("rateio-acima-de-100"))
                .hasMessageContaining("100.01%");
    }

    @Test
    void listaQueSomaExatos100EhAceita() {
        assertThatCode(() -> lista("60.00", "40.00").validar()).doesNotThrowAnyException();
    }

    /** RN03: 80% of 180 kWh is 144 kWh, or 0.0598% of the plant. Rounding up would pass the limit. */
    @ParameterizedTest
    @CsvSource({"180, 0.05", "130, 0.04", "200, 0.06", "301.125, 0.10", "301.12, 0.09"})
    void rn03CotaCobreAte80PorCentoDoConsumo(BigDecimal consumo, BigDecimal esperado) {
        assertThat(DimensionamentoDeCota.percentual(pedido(consumo), GERACAO_DE_JANAUBA)).isEqualTo(esperado);
    }

    @Test
    void consumoMenorQueAMenorCotaEhRecusado() {
        assertThatThrownBy(() -> DimensionamentoDeCota.percentual(pedido(BigDecimal.TEN), GERACAO_DE_JANAUBA))
                .isInstanceOf(RegraViolada.class);
    }

    private static PedidoDeCota pedido(BigDecimal consumo) {
        return new PedidoDeCota("UC-1", "Norte Energia", consumo);
    }

    private static ListaDeRateio lista(String... percentuais) {
        List<Cota> cotas = Stream.of(percentuais)
                .map(p -> new Cota("UC-" + p, new BigDecimal(p), LocalDate.of(2027, 4, 1))).toList();
        return new ListaDeRateio(UUID.randomUUID(), "Janaúba", "Norte Energia", YearMonth.of(2027, 4), cotas);
    }
}
