package br.pucminas.rotaviva.ingestao.regras;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import br.pucminas.rotaviva.plataforma.teste.RelogioDeTeste;

class LimiteDeRitmoTest {

    private final RelogioDeTeste relogio = new RelogioDeTeste(Instant.parse("2027-03-15T09:22:05Z"));
    private final LimiteDeRitmo limite = new LimiteDeRitmo(10, 2_000, relogio);

    @Test
    void loteGuardadoSemSinalPassaDeUmaVez() {
        assertThat(IntStream.range(0, 2_000).allMatch(n -> limite.consumir(1042))).isTrue();
        assertThat(limite.consumir(1042)).isFalse();
    }

    @Test
    void depoisDoLoteVoltaADezPorSegundo() {
        IntStream.range(0, 2_000).forEach(n -> limite.consumir(1042));

        relogio.avancar(Duration.ofSeconds(1));

        assertThat(IntStream.range(0, 10).allMatch(n -> limite.consumir(1042))).isTrue();
        assertThat(limite.consumir(1042)).isFalse();
    }

    @Test
    void cadaVeiculoTemOSeuBalde() {
        IntStream.range(0, 2_000).forEach(n -> limite.consumir(1042));

        assertThat(limite.consumir(1001)).isTrue();
    }
}
