package br.pucminas.aval.simulador.dominio;

import br.pucminas.aval.api.simulador.Parcela;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** Fixed instalments (RN08) and their due dates (RN12). */
public final class TabelaPrice {

    static final MathContext PRECISAO = MathContext.DECIMAL128;

    private TabelaPrice() {
    }

    /** {@code valor × i / (1 − (1 + i)^−n)}, rounded to cents. */
    public static BigDecimal parcela(BigDecimal valor, BigDecimal taxaMensal, int prazoMeses) {
        return valor.multiply(fator(taxaMensal, prazoMeses), PRECISAO).setScale(2, RoundingMode.HALF_UP);
    }

    /** The instalment of one real: the factor the credit policy also uses to find the highest amount (RN05). */
    public static BigDecimal fator(BigDecimal taxaMensal, int prazoMeses) {
        BigDecimal crescimento = BigDecimal.ONE.add(taxaMensal).pow(prazoMeses, PRECISAO);
        BigDecimal desconto = BigDecimal.ONE.subtract(BigDecimal.ONE.divide(crescimento, PRECISAO));
        return taxaMensal.divide(desconto, PRECISAO);
    }

    /** Interest on the balance each month; the last instalment absorbs the rounding difference and zeroes it. */
    public static List<Parcela> cronograma(BigDecimal valor, BigDecimal taxaMensal, int prazoMeses,
                                           LocalDate dataLiberacao) {
        BigDecimal fixa = parcela(valor, taxaMensal, prazoMeses);
        BigDecimal saldo = valor;
        List<Parcela> parcelas = new ArrayList<>(prazoMeses);
        for (int numero = 1; numero <= prazoMeses; numero++) {
            BigDecimal juros = saldo.multiply(taxaMensal).setScale(2, RoundingMode.HALF_UP);
            boolean ultima = numero == prazoMeses;
            BigDecimal amortizacao = ultima ? saldo : fixa.subtract(juros);
            saldo = saldo.subtract(amortizacao);
            LocalDate vencimento = dataLiberacao.plusMonths(numero);
            int dias = (int) ChronoUnit.DAYS.between(dataLiberacao, vencimento);
            parcelas.add(new Parcela(numero, vencimento, dias, juros.add(amortizacao), juros, amortizacao, saldo));
        }
        return List.copyOf(parcelas);
    }
}
