package br.pucminas.martelo.dominio;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

/**
 * What changes during the auction. {@code valorAtual} and {@code lider} are null until the first bid;
 * {@code fimPrevisto} only exists while the lot is open and {@code restante} only while it is paused.
 */
public record EstadoPregao(StatusLote status, long sequencia, BigDecimal valorAtual, Participante lider,
                           Instant fimPrevisto, Duration restante) {

    public static EstadoPregao inicial() {
        return new EstadoPregao(StatusLote.AGUARDANDO, 0, null, null, null, null);
    }

    EstadoPregao abrir(Instant fim) {
        return new EstadoPregao(StatusLote.ABERTO, sequencia + 1, null, null, fim, null);
    }

    EstadoPregao comLance(BigDecimal valor, Participante comprador, Instant fim) {
        return new EstadoPregao(status, sequencia + 1, valor, comprador, fim, null);
    }

    EstadoPregao pausar(Duration falta) {
        return new EstadoPregao(StatusLote.PAUSADO, sequencia + 1, valorAtual, lider, null, falta);
    }

    EstadoPregao retomar(Instant fim) {
        return new EstadoPregao(StatusLote.ABERTO, sequencia + 1, valorAtual, lider, fim, null);
    }

    EstadoPregao encerrar(StatusLote resultado) {
        return new EstadoPregao(resultado, sequencia + 1, valorAtual, lider, null, null);
    }

    /** Going back to the queue is not announced, so the sequence stays. */
    EstadoPregao repassar() {
        return new EstadoPregao(StatusLote.AGUARDANDO, sequencia, null, null, null, null);
    }
}
