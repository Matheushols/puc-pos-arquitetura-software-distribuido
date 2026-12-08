package br.pucminas.volta.carteira.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** RN11: minimum of R$ 20.00, at most the available balance, one at a time. */
public final class RegrasDeSaque {

    private final BigDecimal minimo;

    public RegrasDeSaque(BigDecimal minimo) {
        this.minimo = minimo;
    }

    public void validar(BigDecimal valor, Saldo saldo, boolean haSaqueEmAndamento) {
        if (haSaqueEmAndamento) {
            throw new SaqueEmAndamentoException();
        }
        if (valor.stripTrailingZeros().scale() > 2) {
            throw new SaqueRecusadoException("O valor do saque tem no máximo 2 casas decimais.");
        }
        if (valor.compareTo(minimo) < 0) {
            throw new SaqueRecusadoException("O saque mínimo é de " + reais(minimo) + ".");
        }
        if (valor.compareTo(saldo.disponivel()) > 0) {
            throw new SaqueRecusadoException("O valor passa do saldo disponível (" + reais(saldo.disponivel()) + ").");
        }
    }

    private static String reais(BigDecimal valor) {
        DecimalFormat formato = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.of("pt", "BR")));
        return "R$ " + formato.format(valor.setScale(2, RoundingMode.HALF_UP));
    }
}
