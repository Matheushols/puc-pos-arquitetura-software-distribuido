package br.coop.sol.compensacao.interno;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;

/**
 * ADR-SOL-02: the same rules written a second time, in plain Java and from the text of RN05 to RN07, only to be
 * compared with the SQL. It is slow and obvious on purpose.
 */
record CalculoDeReferencia(List<Tarifa> tarifas, boolean proporcionalAosDias, LocalDate marcoDaTransicao,
                           BigDecimal percentualDoFioB, BigDecimal desconto) {

    record Tarifa(LocalDate vigenteDesde, BigDecimal total, BigDecimal fioB) {
    }

    record Resultado(BigDecimal valorPorKwh, BigDecimal economia, BigDecimal assinatura) {
    }

    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    Resultado calcular(LocalDate conexao, YearMonth mes, BigDecimal compensadoKwh) {
        BigDecimal valor = valorPorKwh(conexao, mes);
        BigDecimal economia = compensadoKwh.multiply(valor).setScale(2, RoundingMode.HALF_UP);
        BigDecimal assinatura = economia.multiply(CEM.subtract(desconto)).divide(CEM, 2, RoundingMode.HALF_UP);
        return new Resultado(valor, economia, assinatura);
    }

    private BigDecimal valorPorKwh(LocalDate conexao, YearMonth mes) {
        int dias = proporcionalAosDias ? mes.lengthOfMonth() : 1;
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal fioB = BigDecimal.ZERO;
        for (int dia = 1; dia <= dias; dia++) {
            Tarifa tarifa = tarifaEm(mes.atDay(dia));
            total = total.add(tarifa.total());
            fioB = fioB.add(tarifa.fioB());
        }
        BigDecimal naoCompensado = conexao.isAfter(marcoDaTransicao) ? percentualDoFioB : BigDecimal.ZERO;
        return total.multiply(CEM).subtract(fioB.multiply(naoCompensado))
                .divide(CEM.multiply(BigDecimal.valueOf(dias)), MathContext.DECIMAL128)
                .setScale(6, RoundingMode.HALF_UP);
    }

    private Tarifa tarifaEm(LocalDate dia) {
        return tarifas.stream().filter(tarifa -> !tarifa.vigenteDesde().isAfter(dia))
                .max(Comparator.comparing(Tarifa::vigenteDesde)).orElseThrow();
    }
}
