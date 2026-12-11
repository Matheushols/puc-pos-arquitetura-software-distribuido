package br.pucminas.aval.credito.dominio;

import br.pucminas.aval.api.credito.DecisaoPolitica;
import br.pucminas.aval.api.credito.EntradaPolitica;
import br.pucminas.aval.api.credito.NivelRisco;
import br.pucminas.aval.api.credito.ResultadoBiro;
import br.pucminas.aval.api.credito.ResultadoPolitica;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/** RN03 to RN06. The flow only reads the result; every rule of credit lives here (section 7.2). */
public final class PoliticaDeCredito {

    public static final String VERSAO = "2026.12-1";

    static final int SCORE_MINIMO = 500;
    static final BigDecimal VALOR_MINIMO = new BigDecimal("1000.00");
    static final BigDecimal COMPROMETIMENTO_MAXIMO = new BigDecimal("0.30");
    static final BigDecimal MULTIPLO_DA_RENDA_PARA_ANALISE = new BigDecimal("2");
    /** Without the bureau, the analyst decides and the offer takes the most conservative band. */
    static final BigDecimal TAXA_SEM_BIRO = new BigDecimal("0.0499");

    private PoliticaDeCredito() {
    }

    public static DecisaoPolitica decidir(EntradaPolitica entrada) {
        ResultadoBiro biro = entrada.biro();
        if (entrada.risco() == NivelRisco.ALTO_RISCO) {
            return recusa("Antifraude: alto risco");
        }
        if (biro.disponivel() && biro.restricao()) {
            return recusa("CPF com restrição ativa no birô");
        }
        if (biro.disponivel() && biro.score() < SCORE_MINIMO) {
            return recusa("Score abaixo de " + SCORE_MINIMO);
        }

        BigDecimal taxa = biro.disponivel() ? taxaDaFaixa(biro.score()) : TAXA_SEM_BIRO;
        BigDecimal valorMaximo = valorQueCabeNaRenda(entrada.valor(), taxa, entrada.prazoMeses(), entrada.renda());
        if (valorMaximo.compareTo(VALOR_MINIMO) < 0) {
            return recusa("Renda insuficiente: a parcela do valor mínimo passa de 30% da renda");
        }

        List<String> motivosDeAnalise = motivosDeAnalise(entrada);
        List<String> motivos = new ArrayList<>(motivosDeAnalise);
        if (valorMaximo.compareTo(entrada.valor()) < 0) {
            motivos.add("Valor reduzido para " + valorMaximo.toPlainString() + ": parcela limitada a 30% da renda");
        }
        ResultadoPolitica resultado = motivosDeAnalise.isEmpty() ? ResultadoPolitica.APROVAR : ResultadoPolitica.MANUAL;
        return new DecisaoPolitica(resultado, taxa, valorMaximo, List.copyOf(motivos), VERSAO);
    }

    /** RN03. */
    static BigDecimal taxaDaFaixa(int score) {
        if (score >= 800) {
            return new BigDecimal("0.0249");
        }
        if (score >= 650) {
            return new BigDecimal("0.0349");
        }
        return new BigDecimal("0.0499");
    }

    /** RN06: the reasons to send the request to an analyst. */
    private static List<String> motivosDeAnalise(EntradaPolitica entrada) {
        List<String> motivos = new ArrayList<>();
        if (!entrada.biro().disponivel()) {
            motivos.add("Birô indisponível");
        }
        if (entrada.valor().compareTo(entrada.renda().multiply(MULTIPLO_DA_RENDA_PARA_ANALISE)) > 0) {
            motivos.add("Valor maior que 2 vezes a renda");
        }
        if (entrada.risco() == NivelRisco.ATENCAO) {
            motivos.add("Antifraude: atenção");
        }
        return motivos;
    }

    /**
     * RN05: the requested amount, or the highest one whose instalment stays within 30% of the income, keeping the
     * term. The instalment is rounded to cents, as the simulator rounds it, so the answer is found from the exact
     * quotient by moving cent by cent: the highest amount whose rounded instalment still fits.
     */
    public static BigDecimal valorQueCabeNaRenda(BigDecimal valor, BigDecimal taxa, int prazoMeses, BigDecimal renda) {
        BigDecimal limite = renda.multiply(COMPROMETIMENTO_MAXIMO).setScale(2, RoundingMode.DOWN);
        BigDecimal fator = fatorPrice(taxa, prazoMeses);
        if (parcela(valor, fator).compareTo(limite) <= 0) {
            return valor.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal centavo = new BigDecimal("0.01");
        BigDecimal maximo = limite.divide(fator, 2, RoundingMode.DOWN);
        while (parcela(maximo.add(centavo), fator).compareTo(limite) <= 0) {
            maximo = maximo.add(centavo);
        }
        while (parcela(maximo, fator).compareTo(limite) > 0) {
            maximo = maximo.subtract(centavo);
        }
        return maximo;
    }

    private static BigDecimal parcela(BigDecimal valor, BigDecimal fator) {
        return valor.multiply(fator, MathContext.DECIMAL128).setScale(2, RoundingMode.HALF_UP);
    }

    /** The Price factor {@code i / (1 − (1 + i)^−n)}: the instalment of one real. */
    private static BigDecimal fatorPrice(BigDecimal taxa, int prazoMeses) {
        MathContext precisao = MathContext.DECIMAL128;
        BigDecimal crescimento = BigDecimal.ONE.add(taxa).pow(prazoMeses, precisao);
        return taxa.divide(BigDecimal.ONE.subtract(BigDecimal.ONE.divide(crescimento, precisao)), precisao);
    }

    private static DecisaoPolitica recusa(String motivo) {
        return new DecisaoPolitica(ResultadoPolitica.RECUSAR, null, null, List.of(motivo), VERSAO);
    }
}
