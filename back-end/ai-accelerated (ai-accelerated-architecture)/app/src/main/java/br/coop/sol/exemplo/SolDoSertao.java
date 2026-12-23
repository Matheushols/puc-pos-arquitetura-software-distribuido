package br.coop.sol.exemplo;

import br.coop.sol.adesao.Cpf;
import br.coop.sol.adesao.NovaAdesao;
import br.coop.sol.adesao.Unidade;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The 3,200 generated subscribers of section 19.1 and the report the distributor would send. Everything comes from
 * the position of the subscriber, so the file in exemplos/ and the data in the database always match.
 */
public final class SolDoSertao {

    public static final String DISTRIBUIDORA = "Norte Energia";
    public static final YearMonth MES = YearMonth.of(2027, 4);
    public static final String UC_DA_DONA_CIDA = "UC-0001-EXEMPLO";

    static final int ASSINANTES_EM_JANAUBA = 2000;
    static final int ASSINANTES_EM_JAIBA = 1200;
    static final BigDecimal GERACAO_DIARIA_JANAUBA = new BigDecimal("8030.00");
    static final BigDecimal GERACAO_DIARIA_JAIBA = new BigDecimal("5353.33");

    private static final int DIAS_DE_ABRIL = 30;
    /** One unit in 220 was not read by the distributor: 14 pending statements (section 14.5). */
    private static final int INTERVALO_DAS_NAO_LIDAS = 220;
    /** One unit in 50 consumed less than its credits and kept a balance. */
    private static final int INTERVALO_COM_SALDO = 50;
    private static final BigDecimal SALDO = new BigDecimal("10.00");

    private SolDoSertao() {
    }

    static List<NovaAdesao> assinantesDeJanauba() {
        return assinantes(0, ASSINANTES_EM_JANAUBA);
    }

    static List<NovaAdesao> assinantesDeJaiba() {
        return assinantes(ASSINANTES_EM_JANAUBA, ASSINANTES_EM_JAIBA);
    }

    /** The content of exemplos/compensacao-2027-04.csv. */
    public static String relatorioDeCompensacao() {
        StringBuilder linhas = new StringBuilder("COMPENSACAO;" + DISTRIBUIDORA + ";" + MES + "\n");
        BigDecimal total = BigDecimal.ZERO;
        int lidas = 0;
        for (int i = 0; i < ASSINANTES_EM_JANAUBA + ASSINANTES_EM_JAIBA; i++) {
            if (naoLida(i)) {
                continue;
            }
            BigDecimal saldo = i % INTERVALO_COM_SALDO == 7 ? SALDO : BigDecimal.ZERO.setScale(2);
            BigDecimal compensado = creditos(i).subtract(saldo);
            linhas.append("UC;").append(numeroUc(i)).append(';').append(compensado.toPlainString())
                    .append(';').append(saldo.toPlainString()).append('\n');
            total = total.add(compensado);
            lidas++;
        }
        return linhas.append("TOTAL;").append(lidas).append(';').append(total.toPlainString()).append('\n').toString();
    }

    private static boolean naoLida(int posicao) {
        return posicao % INTERVALO_DAS_NAO_LIDAS == INTERVALO_DAS_NAO_LIDAS - 1;
    }

    private static List<NovaAdesao> assinantes(int primeiro, int quantidade) {
        return IntStream.range(primeiro, primeiro + quantidade)
                .mapToObj(i -> new NovaAdesao(i == 0 ? "Dona Cida" : "Assinante " + (i + 1), cpf(i),
                        List.of(new Unidade(numeroUc(i), DISTRIBUIDORA, consumoMedio(i)))))
                .toList();
    }

    static String numeroUc(int posicao) {
        return "UC-%04d-EXEMPLO".formatted(posicao + 1);
    }

    /** In Janaúba the quotas are 0.05%, 0.04%, 0.06% and 0.05%, in this order: together, 100% of the plant. */
    private static BigDecimal consumoMedio(int posicao) {
        if (posicao >= ASSINANTES_EM_JANAUBA) {
            return BigDecimal.valueOf(180);
        }
        return BigDecimal.valueOf(switch (posicao % 4) {
            case 1 -> 130;
            case 2 -> 200;
            default -> 180;
        });
    }

    private static BigDecimal creditos(int posicao) {
        boolean janauba = posicao < ASSINANTES_EM_JANAUBA;
        BigDecimal percentual = janauba
                ? new BigDecimal(switch (posicao % 4) {
                    case 1 -> "0.04";
                    case 2 -> "0.06";
                    default -> "0.05";
                })
                : new BigDecimal("0.08");
        return (janauba ? GERACAO_DIARIA_JANAUBA : GERACAO_DIARIA_JAIBA).multiply(BigDecimal.valueOf(DIAS_DE_ABRIL))
                .multiply(percentual).movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
    }

    /** A sequential number with the right check digits: a CPF valid in form, from nobody in particular. */
    private static Cpf cpf(int posicao) {
        String base = "%09d".formatted(posicao + 1);
        for (int digitos = 0; digitos < 100; digitos++) {
            try {
                return new Cpf(base + "%02d".formatted(digitos));
            } catch (IllegalArgumentException outrosDigitos) {
                // Try the next pair of check digits.
            }
        }
        throw new IllegalStateException(base);
    }
}
