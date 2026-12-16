package br.pucminas.bloco.casosdeuso.portas;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Time as a port: the tests freeze it, production reads the system clock. */
public interface Relogio {

    Instant agora();

    /** The time zone of the condominiums (Belo Horizonte). */
    ZoneId fuso();

    default LocalDate hoje() {
        return LocalDate.ofInstant(agora(), fuso());
    }
}
