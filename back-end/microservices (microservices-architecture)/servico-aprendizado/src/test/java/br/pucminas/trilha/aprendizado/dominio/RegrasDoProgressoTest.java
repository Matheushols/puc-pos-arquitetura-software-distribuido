package br.pucminas.trilha.aprendizado.dominio;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class RegrasDoProgressoTest {

    @Test
    void t01AulaDe840sNaPosicao756EstaConcluida() {
        assertThat(RegrasDoProgresso.aulaConcluida(756, 840)).isTrue();
    }

    @Test
    void t02AulaDe840sNaPosicao755NaoEstaConcluida() {
        assertThat(RegrasDoProgresso.aulaConcluida(755, 840)).isFalse();
    }

    @Test
    void t05MesmaAulaDe14MinutosTresVezesNoMesContaUmaVez() {
        int duracao = 14 * 60;
        int contados = 0;
        for (int vez = 0; vez < 3; vez++) {
            ProgressoDaAula aula = ProgressoDaAula.inicio("aula");
            for (int posicao = 15; posicao <= duracao; posicao += 15) {
                ProgressoDaAula depois = aula.avancar(posicao, duracao);
                contados += RegrasDoProgresso.segundosParaRepasse(
                        depois.segundosAssistidos() - aula.segundosAssistidos(), contados, duracao);
                aula = depois;
            }
        }
        assertThat(contados).isEqualTo(duracao);
    }

    @Test
    void pularParaFrenteNaoContaComoAssistido() {
        ProgressoDaAula aula = ProgressoDaAula.inicio("aula").avancar(15, 840).avancar(800, 840);
        assertThat(aula.segundosAssistidos()).isEqualTo(15);
        assertThat(aula.concluida()).as("RN07 olha a posição").isTrue();
        assertThat(aula.avancar(10, 840).concluida()).as("voltar não desfaz a conclusão").isTrue();
    }

    @Test
    void percentualDoCursoComUmaCasaDecimal() {
        EstruturaDoCurso curso = new EstruturaDoCurso("c", 1, "Curso", "Paulo", true, List.of(
                new EstruturaDoCurso.Aula("a1", 1, 800), new EstruturaDoCurso.Aula("a2", 2, 200)));
        Map<String, ProgressoDaAula> progresso = Map.of("a1", new ProgressoDaAula("a1", 290, 290, false));
        assertThat(curso.percentual(progresso)).isEqualTo(29.0);
        assertThat(curso.proximaAula(progresso).aulaId()).isEqualTo("a1");
        assertThat(curso.todasConcluidas(progresso)).isFalse();
    }

    @Test
    void ultrapassar30PorCentoLiberaAvaliacaoUmaVez() {
        Matricula matricula = Matricula.nova("aluno", "c", "COMPRA", java.time.Instant.now());
        assertThat(matricula.atualizarPercentual(29.9)).isFalse();
        assertThat(matricula.atualizarPercentual(30.0)).isTrue();
        assertThat(matricula.atualizarPercentual(45.0)).isFalse();
    }
}
