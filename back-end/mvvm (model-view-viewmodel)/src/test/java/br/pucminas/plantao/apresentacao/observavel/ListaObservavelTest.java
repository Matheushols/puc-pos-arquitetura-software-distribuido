package br.pucminas.plantao.apresentacao.observavel;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ListaObservavelTest {

    @Test
    void avisaQuandoOsItensMudam() {
        ListaObservavel<String> fila = new ListaObservavel<>();
        List<List<String>> recebidas = new ArrayList<>();
        fila.observar(recebidas::add);

        fila.substituir(List.of("P11", "P08"));

        assertThat(fila.itens()).containsExactly("P11", "P08");
        assertThat(recebidas).containsExactly(List.of("P11", "P08"));
    }

    @Test
    void mesmosItensNaMesmaOrdemNaoAvisam() {
        ListaObservavel<String> fila = new ListaObservavel<>();
        fila.substituir(List.of("P11", "P08"));
        List<List<String>> recebidas = new ArrayList<>();
        fila.observar(recebidas::add);

        fila.substituir(List.of("P11", "P08"));

        assertThat(recebidas).isEmpty();
    }

    @Test
    void outraOrdemAvisa() {
        ListaObservavel<String> fila = new ListaObservavel<>();
        fila.substituir(List.of("P07", "P08"));
        List<List<String>> recebidas = new ArrayList<>();
        fila.observar(recebidas::add);

        fila.substituir(List.of("P08", "P07"));

        assertThat(recebidas).hasSize(1);
    }
}
