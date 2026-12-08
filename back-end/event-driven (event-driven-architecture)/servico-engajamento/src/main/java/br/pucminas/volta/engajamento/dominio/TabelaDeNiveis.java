package br.pucminas.volta.engajamento.dominio;

import br.pucminas.volta.eventos.engajamento.Nivel;

import java.math.BigDecimal;
import java.util.Optional;

/** RN13: the level comes from the confirmed total of the last 12 months. */
public final class TabelaDeNiveis {

    private static final BigDecimal PISO_PRATA = new BigDecimal("300.00");
    private static final BigDecimal PISO_OURO = new BigDecimal("1500.00");

    private TabelaDeNiveis() {
    }

    public static Nivel nivelPara(BigDecimal totalDozeMeses) {
        if (totalDozeMeses.compareTo(PISO_OURO) >= 0) {
            return Nivel.OURO;
        }
        return totalDozeMeses.compareTo(PISO_PRATA) >= 0 ? Nivel.PRATA : Nivel.BRONZE;
    }

    public static BigDecimal multiplicador(Nivel nivel) {
        return switch (nivel) {
            case BRONZE -> new BigDecimal("1.00");
            case PRATA -> new BigDecimal("1.10");
            case OURO -> new BigDecimal("1.25");
        };
    }

    public static Optional<Nivel> proximo(Nivel nivel) {
        return switch (nivel) {
            case BRONZE -> Optional.of(Nivel.PRATA);
            case PRATA -> Optional.of(Nivel.OURO);
            case OURO -> Optional.empty();
        };
    }

    public static BigDecimal piso(Nivel nivel) {
        return switch (nivel) {
            case BRONZE -> BigDecimal.ZERO;
            case PRATA -> PISO_PRATA;
            case OURO -> PISO_OURO;
        };
    }
}
