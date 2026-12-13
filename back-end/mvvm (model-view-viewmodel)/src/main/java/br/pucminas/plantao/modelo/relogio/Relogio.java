package br.pucminas.plantao.modelo.relogio;

import br.pucminas.plantao.modelo.eventos.Inscricao;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.function.Consumer;

/** Section 7.3: time comes from an injected clock, so the tests control it. It also ticks every 15 seconds. */
public interface Relogio {

    Instant agora();

    ZoneId fuso();

    Inscricao aCadaTique(Consumer<Instant> ouvinte);

    default LocalDate hoje() {
        return LocalDate.ofInstant(agora(), fuso());
    }
}
