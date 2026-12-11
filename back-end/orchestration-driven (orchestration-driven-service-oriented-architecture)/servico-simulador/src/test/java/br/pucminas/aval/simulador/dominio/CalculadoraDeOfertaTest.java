package br.pucminas.aval.simulador.dominio;

import br.pucminas.aval.api.simulador.Oferta;
import br.pucminas.aval.api.simulador.ParametrosOferta;
import br.pucminas.aval.api.simulador.Parcela;
import br.pucminas.aval.api.simulador.Simulacao;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Section 15.3: R$ 10,000.00 in 12 instalments at 3.49% a month, released on 14/12/2026. */
class CalculadoraDeOfertaTest {

    private static final LocalDate LIBERACAO = LocalDate.of(2026, 12, 14);
    private final Simulacao lucas = CalculadoraDeOferta.calcular(
            new ParametrosOferta(new BigDecimal("10000"), 12, new BigDecimal("0.0349"), LIBERACAO));

    @Test
    void t01ParcelaUltimaParcelaETotal() {
        Oferta oferta = lucas.oferta();
        assertThat(oferta.valorParcela()).isEqualByComparingTo("1034.23");
        assertThat(oferta.valorUltimaParcela()).isEqualByComparingTo("1034.26");
        assertThat(oferta.totalAPagar()).isEqualByComparingTo("12410.79");
        assertThat(oferta.jurosTotais()).isEqualByComparingTo("2410.79");
        assertThat(oferta.taxaAnual()).isEqualByComparingTo("0.5093");
    }

    @Test
    void cronogramaDoTrechoDaSecao15() {
        List<Parcela> cronograma = lucas.cronograma();
        assertThat(cronograma).hasSize(12);
        assertThat(cronograma.getFirst()).isEqualTo(new Parcela(1, LocalDate.of(2027, 1, 14), 31,
                new BigDecimal("1034.23"), new BigDecimal("349.00"), new BigDecimal("685.23"), new BigDecimal("9314.77")));
        assertThat(cronograma.get(1).juros()).isEqualByComparingTo("325.09");
        assertThat(cronograma.get(1).amortizacao()).isEqualByComparingTo("709.14");
        Parcela ultima = cronograma.getLast();
        assertThat(ultima.vencimento()).isEqualTo(LocalDate.of(2027, 12, 14));
        assertThat(ultima.dias()).isEqualTo(365);
        assertThat(ultima.juros()).isEqualByComparingTo("34.88");
        assertThat(ultima.amortizacao()).isEqualByComparingTo("999.38");
        assertThat(ultima.saldoDevedor()).isEqualByComparingTo("0");
    }

    @Test
    void t02IofEValorLiberado() {
        assertThat(Iof.diario(lucas.cronograma())).isEqualByComparingTo("172.12");
        assertThat(Iof.adicional(new BigDecimal("10000"))).isEqualByComparingTo("38.00");
        assertThat(lucas.oferta().iof()).isEqualByComparingTo("210.12");
        assertThat(lucas.oferta().valorLiberado()).isEqualByComparingTo("9789.88");
    }

    @Test
    void t03CustoEfetivoTotal() {
        assertThat(lucas.oferta().cetMensal()).isEqualByComparingTo("0.0380");
        assertThat(lucas.oferta().cetAnual()).isEqualByComparingTo("0.5651");
    }

    @Test
    void iofDiarioLimitadoA365Dias() {
        Simulacao longo = CalculadoraDeOferta.calcular(
                new ParametrosOferta(new BigDecimal("10000"), 24, new BigDecimal("0.0249"), LIBERACAO));
        assertThat(longo.cronograma().getLast().dias()).isGreaterThan(365);
        BigDecimal semLimite = longo.cronograma().stream()
                .map(p -> p.amortizacao().multiply(BigDecimal.valueOf(p.dias())))
                .reduce(BigDecimal.ZERO, BigDecimal::add).multiply(Iof.ALIQUOTA_DIARIA);
        assertThat(Iof.diario(longo.cronograma())).isLessThan(semLimite);
    }

    @Test
    void vencimentoNoFimDoMesQuandoODiaNaoExiste() {
        List<Parcela> cronograma = TabelaPrice.cronograma(new BigDecimal("1000"), new BigDecimal("0.0249"), 6,
                LocalDate.of(2027, 1, 31));
        assertThat(cronograma.getFirst().vencimento()).isEqualTo(LocalDate.of(2027, 2, 28));
        assertThat(cronograma.get(1).vencimento()).isEqualTo(LocalDate.of(2027, 3, 31));
    }
}
