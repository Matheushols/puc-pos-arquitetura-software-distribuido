package br.pucminas.aval.simulador.dominio;

import br.pucminas.aval.api.simulador.Parcela;

import java.util.List;

/**
 * The monthly rate that makes the net amount released equal to the instalments, each discounted by the days until its
 * due date, in months of 30 days (RN10). Found by bisection: the present value only falls as the rate rises.
 */
public final class CustoEfetivoTotal {

    private static final double MESES_POR_DIA = 1.0 / 30.0;
    private static final double TAXA_MAXIMA = 1.0;
    private static final int ITERACOES = 200;

    private CustoEfetivoTotal() {
    }

    public static double mensal(double valorLiberado, List<Parcela> cronograma) {
        double baixa = 0.0;
        double alta = TAXA_MAXIMA;
        for (int i = 0; i < ITERACOES; i++) {
            double meio = (baixa + alta) / 2;
            if (valorPresente(meio, cronograma) > valorLiberado) {
                baixa = meio;
            } else {
                alta = meio;
            }
        }
        return (baixa + alta) / 2;
    }

    public static double anual(double mensal) {
        return Math.pow(1 + mensal, 12) - 1;
    }

    private static double valorPresente(double taxa, List<Parcela> cronograma) {
        double soma = 0;
        for (Parcela parcela : cronograma) {
            soma += parcela.valor().doubleValue() / Math.pow(1 + taxa, parcela.dias() * MESES_POR_DIA);
        }
        return soma;
    }
}
