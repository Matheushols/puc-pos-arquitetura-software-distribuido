package br.pucminas.trilha.avaliacoes.eventos;

import br.pucminas.trilha.testes.ContratoDeEventos;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** T24 for Avaliações. */
class ContratoDosEventosTest {

    @Test
    void notaSegueOContratoComESemMedia() {
        ContratoDeEventos.verificarPublicacao(new NotaDoCursoAtualizada("docker-do-zero", new BigDecimal("4.6"), 12,
                false));
        ContratoDeEventos.verificarPublicacao(new NotaDoCursoAtualizada("docker-do-zero", null, 4, true));
    }

    @Test
    void leOsEventosQueConsome() {
        assertThat(ContratoDeEventos.lerExemplo(ProgressoMarcado.class).percentual()).isGreaterThanOrEqualTo(30);
        assertThat(ContratoDeEventos.lerExemplo(AcessoRevogado.class).cursoId()).isEqualTo("docker-do-zero");
    }
}
