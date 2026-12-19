package br.pucminas.martelo.simulador;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

class RelatorioTest {

    @Test
    void percentis() {
        List<Integer> deUmACem = IntStream.rangeClosed(1, 100).boxed().toList();

        assertThat(Relatorio.percentil(deUmACem, 95)).isEqualTo(95);
        assertThat(Relatorio.percentil(deUmACem, 50)).isEqualTo(50);
        assertThat(Relatorio.percentil(List.of(7), 99)).isEqualTo(7);
        assertThat(Relatorio.percentil(List.of(), 95)).isZero();
    }
}
