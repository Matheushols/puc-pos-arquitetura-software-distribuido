package br.pucminas.trilha.busca.eventos;

import br.pucminas.trilha.testes.ContratoDeEventos;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** T24 for Busca, consumer side only: it publishes nothing. */
class ContratoDosEventosTest {

    @Test
    void leOsEventosQueConsome() {
        CursoPublicado publicado = ContratoDeEventos.lerExemplo(CursoPublicado.class);
        assertThat(publicado.duracaoTotalSegundos()).isEqualTo(33600);
        assertThat(publicado.precoAvulso()).isEqualByComparingTo("197.00");
        assertThat(ContratoDeEventos.lerExemplo(CursoAtualizado.class).versao()).isPositive();
        assertThat(ContratoDeEventos.lerExemplo(CursoDespublicado.class).cursoId()).isEqualTo("docker-do-zero");
        assertThat(ContratoDeEventos.lerExemplo(NotaDoCursoAtualizada.class).cursoId()).isEqualTo("docker-do-zero");
    }
}
