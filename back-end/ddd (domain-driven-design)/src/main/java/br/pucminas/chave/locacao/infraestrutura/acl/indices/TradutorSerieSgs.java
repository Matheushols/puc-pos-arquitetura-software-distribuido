package br.pucminas.chave.locacao.infraestrutura.acl.indices;

import br.pucminas.chave.locacao.dominio.contrato.IndiceIndisponivel;
import br.pucminas.chave.locacao.dominio.contrato.PercentualAcumulado;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Section 8, anticorruption layer: the public time series come with series codes, dates as "01/12/2027" text and
 * numbers with a decimal comma ("4,5"). Everything is translated here into the {@link PercentualAcumulado} of
 * the Chave model; nothing of this format reaches the domain.
 */
final class TradutorSerieSgs {

    static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** One item of the series, exactly as the source sends it. */
    record ValorDaSerie(String data, String valor) {
    }

    private TradutorSerieSgs() {
    }

    static PercentualAcumulado traduzir(List<ValorDaSerie> valores, SeriesDeIndices.Tipo tipo, YearMonth ultimoMes) {
        Map<YearMonth, BigDecimal> porMes = valores.stream().collect(Collectors.toMap(
                v -> YearMonth.from(LocalDate.parse(v.data().trim(), DATA)),
                v -> numero(v.valor()),
                (primeiro, segundo) -> segundo));
        return switch (tipo) {
            case ACUMULADO_12_MESES -> new PercentualAcumulado(exigir(porMes, ultimoMes));
            case MENSAL -> compor(porMes, ultimoMes);
        };
    }

    /** "4,5" and "4.5" are both 4.5. */
    static BigDecimal numero(String texto) {
        return new BigDecimal(texto.trim().replace(',', '.'));
    }

    private static PercentualAcumulado compor(Map<YearMonth, BigDecimal> porMes, YearMonth ultimoMes) {
        BigDecimal fator = BigDecimal.ONE;
        for (YearMonth mes = ultimoMes.minusMonths(11); !mes.isAfter(ultimoMes); mes = mes.plusMonths(1)) {
            BigDecimal variacao = exigir(porMes, mes).divide(BigDecimal.valueOf(100), MathContext.DECIMAL64);
            fator = fator.multiply(BigDecimal.ONE.add(variacao), MathContext.DECIMAL64);
        }
        return new PercentualAcumulado(fator.subtract(BigDecimal.ONE).multiply(BigDecimal.valueOf(100)));
    }

    private static BigDecimal exigir(Map<YearMonth, BigDecimal> porMes, YearMonth mes) {
        BigDecimal valor = porMes.get(mes);
        if (valor == null) throw new IndiceIndisponivel("a fonte ainda não publicou " + mes);
        return valor;
    }
}
