package br.pucminas.trilha.avaliacoes.dominio;

import br.pucminas.trilha.plataforma.erros.RegraVioladaException;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotaDoCursoTest {

    @Test
    void t14ComQuatroAvaliacoesOCursoENovo() {
        NotaDoCurso nota = NotaDoCurso.de("c", 20, 4);
        assertThat(nota.novo()).isTrue();
        assertThat(nota.nota()).isNull();
    }

    @Test
    void mediaComUmaCasaDecimal() {
        assertThat(NotaDoCurso.de("c", 23, 5).nota()).isEqualByComparingTo("4.6");
        assertThat(NotaDoCurso.de("c", 29, 7).nota()).isEqualByComparingTo("4.1");
        assertThat(NotaDoCurso.de("c", 31, 7).nota()).as("4,428 arredonda para 4,4").isEqualByComparingTo("4.4");
    }

    @Test
    void notaDe1A5() {
        assertThatThrownBy(() -> Avaliacao.nova("a", "c", 6, null, Instant.now()))
                .isInstanceOf(RegraVioladaException.class);
        Avaliacao avaliacao = Avaliacao.nova("a", "c", 4, "Bom", Instant.now());
        avaliacao.ocultar(Instant.now());
        assertThat(avaliacao.comentarioVisivel()).isNull();
        avaliacao.editar(5, "Ótimo", Instant.now());
        assertThat(avaliacao.comentarioVisivel()).isEqualTo("Ótimo");
    }
}
