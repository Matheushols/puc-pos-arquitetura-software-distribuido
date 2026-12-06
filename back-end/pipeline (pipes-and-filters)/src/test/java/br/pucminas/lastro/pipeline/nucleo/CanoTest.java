package br.pucminas.lastro.pipeline.nucleo;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CanoTest {

    @Test
    void entregaNaOrdemDeEnvioEDepoisOFim() {
        Cano<String> cano = new Cano<>(3);
        cano.enviar("a");
        cano.enviar("b");
        cano.fechar();

        assertThat(cano.receber()).contains("a");
        assertThat(cano.receber()).contains("b");
        assertThat(cano.receber()).isEmpty();
    }

    @Test
    void esperaInterrompidaViraPipelineInterrompido() {
        Cano<String> cano = new Cano<>(1);
        Thread.currentThread().interrupt();

        assertThatThrownBy(cano::receber).isInstanceOf(PipelineInterrompido.class);
        assertThat(Thread.interrupted()).isTrue();
    }
}
