package br.coop.sol.rateio;

import br.coop.sol.plataforma.erros.RegraViolada;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

/** What the distributor receives: the percentage of each unit of a plant from a billing cycle on. */
public record ListaDeRateio(UUID usinaId, String usina, String distribuidora, YearMonth ciclo, List<Cota> cotas) {

    private static final BigDecimal TOTAL_DA_USINA = BigDecimal.valueOf(100);

    public ListaDeRateio {
        cotas = List.copyOf(cotas);
    }

    public BigDecimal somaPercentuais() {
        return cotas.stream().map(Cota::percentual).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** RN02: a list that hands out more than the plant injects is never generated. */
    public void validar() {
        if (cotas.isEmpty()) {
            throw RegraViolada.conflito("lista-vazia", "A usina " + usina + " não tem cotas no ciclo " + ciclo + ".");
        }
        if (somaPercentuais().compareTo(TOTAL_DA_USINA) > 0) {
            throw RegraViolada.conflito("rateio-acima-de-100",
                    "As cotas da usina " + usina + " somam " + somaPercentuais().toPlainString() + "%.");
        }
    }
}
