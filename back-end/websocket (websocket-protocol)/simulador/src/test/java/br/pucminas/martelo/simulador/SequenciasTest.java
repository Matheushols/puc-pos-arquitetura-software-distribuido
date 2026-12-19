package br.pucminas.martelo.simulador;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

import br.pucminas.martelo.simulador.Sequencias.Decisao;

class SequenciasTest {

    private final Sequencias sequencias = new Sequencias();

    @Test
    void t13_seq9DepoisDa7PedeRecuperacao() {
        sequencias.estado(14, 7);

        assertThat(sequencias.receber(14, 9)).isEqualTo(Decisao.PEDIR_RECUPERACAO);
        assertThat(sequencias.ultimas()).isEqualTo(Map.of(14, 7L));

        assertThat(sequencias.receber(14, 8)).isEqualTo(Decisao.ENTREGAR);
        assertThat(sequencias.receber(14, 9)).isEqualTo(Decisao.ENTREGAR);
    }

    @Test
    void repetidaEhIgnorada() {
        sequencias.estado(14, 7);

        assertThat(sequencias.receber(14, 7)).isEqualTo(Decisao.IGNORAR_REPETIDA);
        assertThat(sequencias.receber(14, 3)).isEqualTo(Decisao.IGNORAR_REPETIDA);
    }

    @Test
    void cadaLoteTemASuaSequencia() {
        sequencias.estado(14, 7);

        assertThat(sequencias.receber(15, 1)).isEqualTo(Decisao.ENTREGAR);
        assertThat(sequencias.receber(14, 8)).isEqualTo(Decisao.ENTREGAR);
    }
}
