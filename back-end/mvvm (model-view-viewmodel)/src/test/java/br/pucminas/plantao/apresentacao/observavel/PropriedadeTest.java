package br.pucminas.plantao.apresentacao.observavel;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PropriedadeTest {

    @Test
    void avisaOsOuvintesQuandoOValorMuda() {
        Propriedade<String> nome = new Propriedade<>("Ana");
        List<String> recebidos = new ArrayList<>();
        nome.observar(recebidos::add);

        nome.definir("Bia");

        assertThat(nome.get()).isEqualTo("Bia");
        assertThat(recebidos).containsExactly("Bia");
    }

    @Test
    void naoAvisaQuandoOValorEOMesmo() {
        Propriedade<Integer> minutos = new Propriedade<>(5);
        List<Integer> recebidos = new ArrayList<>();
        minutos.observar(recebidos::add);

        minutos.definir(5);

        assertThat(recebidos).isEmpty();
    }

    @Test
    void assinaturaCanceladaNaoRecebeMais() {
        Propriedade<Integer> minutos = new Propriedade<>(0);
        List<Integer> recebidos = new ArrayList<>();
        Assinatura assinatura = minutos.observar(recebidos::add);

        assinatura.cancelar();
        minutos.definir(1);

        assertThat(recebidos).isEmpty();
        assertThat(minutos.quantidadeDeOuvintes()).isZero();
    }

    @Test
    void propriedadeCalculadaAcompanhaAsFontes() {
        Propriedade<Boolean> livre = new Propriedade<>(false);
        Propriedade<Integer> naFila = new Propriedade<>(0);
        Propriedade<Boolean> podeChamar = Propriedade.calculada(() -> livre.get() && naFila.get() > 0, livre, naFila);

        livre.definir(true);
        assertThat(podeChamar.get()).isFalse();
        naFila.definir(2);
        assertThat(podeChamar.get()).isTrue();
    }
}
