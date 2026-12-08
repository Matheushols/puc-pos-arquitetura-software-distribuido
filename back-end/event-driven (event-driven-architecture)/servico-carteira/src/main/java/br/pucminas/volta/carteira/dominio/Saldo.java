package br.pucminas.volta.carteira.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/**
 * RN10: the balance is the result of the statement. {@code versao} is the number of entries, so it only grows and
 * lets the cache tell an old balance from a new one (section 11.3).
 */
public record Saldo(BigDecimal disponivel, BigDecimal pendente, long versao) {

    public static Saldo doExtrato(Map<TipoLancamento, BigDecimal> somaPorTipo, long quantidadeDeLancamentos) {
        BigDecimal disponivel = BigDecimal.ZERO;
        BigDecimal pendente = BigDecimal.ZERO;
        for (var soma : somaPorTipo.entrySet()) {
            disponivel = disponivel.add(soma.getValue().multiply(BigDecimal.valueOf(soma.getKey().sinalDisponivel())));
            pendente = pendente.add(soma.getValue().multiply(BigDecimal.valueOf(soma.getKey().sinalPendente())));
        }
        return new Saldo(disponivel.setScale(2, RoundingMode.UNNECESSARY), pendente.setScale(2, RoundingMode.UNNECESSARY),
                quantidadeDeLancamentos);
    }
}
