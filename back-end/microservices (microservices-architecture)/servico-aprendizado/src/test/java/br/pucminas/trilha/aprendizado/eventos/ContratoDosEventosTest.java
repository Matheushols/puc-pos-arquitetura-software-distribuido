package br.pucminas.trilha.aprendizado.eventos;

import br.pucminas.trilha.testes.ContratoDeEventos;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** T24 for Aprendizado: published events and the examples it reads. */
class ContratoDosEventosTest {

    private static final String BEATRIZ = "8d2e4f6a-1c3b-4a5d-8e7f-9a0b1c2d3e02";

    @Test
    void eventosPublicadosSeguemOContrato() {
        UUID matricula = UUID.randomUUID();
        ContratoDeEventos.verificarPublicacao(new ProgressoMarcado(matricula, BEATRIZ, "docker-do-zero", 30.4));
        ContratoDeEventos.verificarPublicacao(new CursoConcluido(matricula, BEATRIZ, "Beatriz Souza",
                "docker-do-zero", "Docker do zero", "Paulo Mendes", 33600, LocalDate.of(2026, 12, 19)));
        ContratoDeEventos.verificarPublicacao(new AcessoRevogado(matricula, BEATRIZ, "docker-do-zero", "REEMBOLSO"));
        ContratoDeEventos.verificarPublicacao(new MinutosAssistidosDoDia(BEATRIZ, "docker-do-zero",
                LocalDate.of(2026, 12, 5), 2400, Origem.ASSINATURA));
    }

    @Test
    void leOsEventosQueConsome() {
        assertThat(ContratoDeEventos.lerExemplo(CursoPublicado.class).aulas()).hasSize(42);
        assertThat(ContratoDeEventos.lerExemplo(CursoAtualizado.class).aulas()).isNotEmpty();
        assertThat(ContratoDeEventos.lerExemplo(CursoDespublicado.class).cursoId()).isEqualTo("docker-do-zero");
        assertThat(ContratoDeEventos.lerExemplo(AcessoConcedido.class).referenciaId()).isNotNull();
        assertThat(ContratoDeEventos.lerExemplo(AssinaturaSuspensa.class).assinaturaId()).isNotNull();
        assertThat(ContratoDeEventos.lerExemplo(Reembolsado.class).origem()).isNotBlank();
    }
}
