package br.pucminas.garagem.precos.financiamento;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

import br.pucminas.garagem.plataforma.erros.ErroDeOperacao;

/** RN07: fixed installments (Price table), with a minimum down payment and a range of terms. */
public final class CalculadoraFinanciamento {

    private static final MathContext PRECISAO = MathContext.DECIMAL64;
    private static final BigDecimal CEM = BigDecimal.valueOf(100);
    private static final BigDecimal ENTRADA_MINIMA = new BigDecimal("0.20");
    private static final int PRAZO_MINIMO = 12;
    private static final int PRAZO_MAXIMO = 60;

    private CalculadoraFinanciamento() {
    }

    public static void validar(BigDecimal preco, BigDecimal entrada, int parcelas) {
        if (entrada.compareTo(preco.multiply(ENTRADA_MINIMA)) < 0) {
            throw invalida("A entrada mínima é de 20% do preço");
        }
        if (entrada.compareTo(preco) >= 0) {
            throw invalida("A entrada precisa ser menor que o preço");
        }
        if (parcelas < PRAZO_MINIMO || parcelas > PRAZO_MAXIMO) {
            throw invalida("O prazo vai de " + PRAZO_MINIMO + " a " + PRAZO_MAXIMO + " meses");
        }
    }

    /** installment = amount × rate ÷ (1 − (1 + rate)^−n). The total uses the installment before rounding. */
    public static Simulacao simular(BigDecimal preco, BigDecimal entrada, int parcelas, BigDecimal taxaMensal) {
        validar(preco, entrada, parcelas);
        BigDecimal financiado = preco.subtract(entrada);
        BigDecimal parcela = parcela(financiado, parcelas, taxaMensal.divide(CEM, PRECISAO));
        BigDecimal total = centavos(parcela.multiply(BigDecimal.valueOf(parcelas), PRECISAO));
        return new Simulacao(entrada, financiado, parcelas, taxaMensal, centavos(parcela), total,
                total.subtract(financiado));
    }

    private static BigDecimal parcela(BigDecimal financiado, int parcelas, BigDecimal taxa) {
        if (taxa.signum() == 0) {
            return financiado.divide(BigDecimal.valueOf(parcelas), PRECISAO);
        }
        BigDecimal fator = BigDecimal.ONE.add(taxa).pow(-parcelas, PRECISAO);
        return financiado.multiply(taxa, PRECISAO).divide(BigDecimal.ONE.subtract(fator), PRECISAO);
    }

    private static BigDecimal centavos(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }

    private static ErroDeOperacao invalida(String mensagem) {
        return new ErroDeOperacao("SIMULACAO_INVALIDA", mensagem);
    }
}
