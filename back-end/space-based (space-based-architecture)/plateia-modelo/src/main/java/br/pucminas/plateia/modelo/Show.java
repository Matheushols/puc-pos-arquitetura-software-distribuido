package br.pucminas.plateia.modelo;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

/** Reference data, replicated whole in every processing unit. */
public record Show(
        String showId,
        String nome,
        String local,
        Instant abertura,
        Instant inicio,
        int lotacao,
        int cotaMeia,
        BigDecimal taxaConveniencia) implements Serializable {

    /** RN10: at most 40% of the tickets can be half price. */
    public static int cotaMeiaPara(int lotacao) {
        return lotacao * 40 / 100;
    }

    public boolean abriu(Instant agora) {
        return !agora.isBefore(abertura);
    }
}
