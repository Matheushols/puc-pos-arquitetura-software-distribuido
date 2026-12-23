package br.coop.sol.compensacao.interno;

import br.coop.sol.compensacao.Demonstrativo;
import br.coop.sol.compensacao.interno.CalculoDeReferencia.Resultado;
import br.coop.sol.compensacao.interno.CalculoDeReferencia.Tarifa;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.BigRange;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.Scale;
import net.jqwik.api.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static br.coop.sol.compensacao.interno.BancoDoCalculo.DEMONSTRATIVOS;
import static br.coop.sol.compensacao.interno.BancoDoCalculo.JDBC;
import static org.assertj.core.api.Assertions.assertThat;

/** T10: the INSERT ... SELECT of production against the reference in Java, 200 closings with 5 units each. */
class ComparacaoComReferenciaIT {

    private static final AtomicInteger SEQUENCIA = new AtomicInteger();
    private static final LocalDate MARCO = LocalDate.of(2023, 1, 7);

    @Property(tries = 200)
    void t10SqlIgualAReferencia(
            @ForAll @IntRange(min = 2023, max = 2028) int ano,
            @ForAll @IntRange(min = 1, max = 12) int numeroDoMes,
            @ForAll @IntRange(min = -900, max = 900) int diasDoMarcoAteAConexao,
            @ForAll @IntRange(min = 1, max = 28) int diaDaTarifaNova,
            @ForAll boolean proporcional,
            @ForAll @BigRange(min = "0.40", max = "2.00") @Scale(5) BigDecimal tarifaAntiga,
            @ForAll @BigRange(min = "0.40", max = "2.00") @Scale(5) BigDecimal tarifaNova,
            @ForAll @BigRange(min = "0.00", max = "0.40") @Scale(5) BigDecimal fioB,
            @ForAll @Size(5) List<@BigRange(min = "0.00", max = "5000.00") @Scale(2) BigDecimal> compensados) {
        YearMonth mes = YearMonth.of(ano, numeroDoMes);
        LocalDate conexao = MARCO.plusDays(diasDoMarcoAteAConexao);
        List<Tarifa> tarifas = List.of(new Tarifa(mes.minusMonths(3).atDay(1), tarifaAntiga, fioB),
                new Tarifa(mes.atDay(diaDaTarifaNova), tarifaNova, fioB));
        String caso = "Caso-" + SEQUENCIA.incrementAndGet();
        BancoDoCalculo.regra(caso, proporcional);
        // A tariff that starts on the first day of the period replaces nothing: the dates are always different.
        tarifas.forEach(t -> BancoDoCalculo.tarifa(caso, t.vigenteDesde(), t.total(), t.fioB()));
        UUID usina = BancoDoCalculo.usina(caso, conexao);
        for (int i = 0; i < compensados.size(); i++) {
            participar(usina, mes, caso + "-" + i, compensados.get(i));
        }

        DEMONSTRATIVOS.calcular(usina, mes);

        CalculoDeReferencia referencia = new CalculoDeReferencia(tarifas, proporcional, MARCO,
                percentualDoFioB(ano), BigDecimal.valueOf(15));
        for (int i = 0; i < compensados.size(); i++) {
            Demonstrativo calculado = DEMONSTRATIVOS.buscar(caso + "-" + i, mes).orElseThrow();
            Resultado esperado = referencia.calcular(conexao, mes, compensados.get(i));
            assertThat(calculado.valorPorKwh()).isEqualByComparingTo(esperado.valorPorKwh());
            assertThat(calculado.economia()).isEqualByComparingTo(esperado.economia());
            assertThat(calculado.assinatura()).isEqualByComparingTo(esperado.assinatura());
        }
    }

    private static void participar(UUID usina, YearMonth mes, String numeroUc, BigDecimal compensado) {
        JDBC.sql("INSERT INTO compensacao.participante VALUES (?, ?, ?, 1)")
                .params(usina, mes.toString(), numeroUc).update();
        JDBC.sql("INSERT INTO compensacao.compensacao VALUES (?, ?, ?, 0)")
                .params(numeroUc, mes.toString(), compensado).update();
    }

    /** RN06, written again on purpose: the reference does not read the tables it checks. */
    private static BigDecimal percentualDoFioB(int ano) {
        return BigDecimal.valueOf(15L * (ano - 2022));
    }
}
