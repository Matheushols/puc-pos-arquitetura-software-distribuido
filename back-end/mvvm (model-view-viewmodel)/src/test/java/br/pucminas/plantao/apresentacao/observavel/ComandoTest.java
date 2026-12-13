package br.pucminas.plantao.apresentacao.observavel;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class ComandoTest {

    @Test
    void executaSoQuandoHabilitado() {
        AtomicInteger execucoes = new AtomicInteger();
        Propriedade<Boolean> habilitado = new Propriedade<>(false);
        Comando comando = Comando.de(execucoes::incrementAndGet, habilitado);

        comando.executar();
        habilitado.definir(true);
        comando.executar();

        assertThat(execucoes).hasValue(1);
        assertThat(comando.habilitado()).isSameAs(habilitado);
    }
}
