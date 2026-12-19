package br.pucminas.martelo.simulador;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

class EsperaTest {

    private final Espera espera = new Espera(new Random(1));

    @Test
    void cresceAteDezSegundosComSorteioEntreMetadeEOValorCheio() {
        for (long cheia : List.of(500L, 1000L, 2000L, 4000L, 8000L, 10_000L, 10_000L)) {
            assertThat(espera.proxima().toMillis()).isBetween(cheia / 2, cheia);
        }
    }

    @Test
    void voltaAoInicioDepoisDeConectar() {
        for (int i = 0; i < 6; i++) {
            espera.proxima();
        }
        espera.conectou();

        assertThat(espera.proxima().toMillis()).isBetween(250L, 500L);
    }
}
