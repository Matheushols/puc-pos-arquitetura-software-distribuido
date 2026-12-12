package br.pucminas.trilha.catalogo.dominio;

import br.pucminas.trilha.catalogo.exemplo.CursoDeExemplo;
import br.pucminas.trilha.plataforma.erros.AcessoNegadoException;
import br.pucminas.trilha.plataforma.erros.ConflitoException;
import br.pucminas.trilha.plataforma.erros.RegraVioladaException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CursoTest {

    private static final String PAULO = CursoDeExemplo.PAULO;

    @Test
    void cursoDeExemploTem42AulasE560Minutos() {
        Conteudo conteudo = CursoDeExemplo.conteudo();

        assertThat(conteudo.modulos()).hasSize(6);
        assertThat(conteudo.modulos().stream().mapToInt(m -> m.aulas().size()).sum()).isEqualTo(42);
        assertThat(conteudo.duracaoTotalSegundos()).isEqualTo(560 * 60);
        assertThat(conteudo.modulos().getLast().aulas().getLast().duracaoSegundos()).isEqualTo(840);
    }

    @Test
    void rn01LimitaModulosEAulas() {
        Modulo umaAula = new Modulo("M", List.of(new Aula("a1", "A", 60, "v1")));
        List<Modulo> vinteEUm = Collections.nCopies(21, umaAula);
        List<Aula> trintaEUma = java.util.stream.IntStream.rangeClosed(1, 31)
                .mapToObj(i -> new Aula("a" + i, "A", 60, "v")).toList();

        assertThatThrownBy(() -> rascunho(conteudo(vinteEUm, "197.00"))).isInstanceOf(RegraVioladaException.class);
        assertThatThrownBy(() -> rascunho(conteudo(List.of(new Modulo("M", trintaEUma)), "197.00")))
                .isInstanceOf(RegraVioladaException.class);
        assertThatThrownBy(() -> rascunho(conteudo(List.of(new Modulo("M", List.of())), "197.00")))
                .isInstanceOf(RegraVioladaException.class);
        assertThatThrownBy(() -> rascunho(conteudo(List.of(new Modulo("M", List.of(new Aula("a", "A", 0, "v")))),
                "197.00"))).isInstanceOf(RegraVioladaException.class);
    }

    @Test
    void rn04PrecoEntre2990E997() {
        List<Modulo> modulos = CursoDeExemplo.conteudo().modulos();

        assertThatThrownBy(() -> rascunho(conteudo(modulos, "29.89"))).isInstanceOf(RegraVioladaException.class);
        assertThatThrownBy(() -> rascunho(conteudo(modulos, "997.01"))).isInstanceOf(RegraVioladaException.class);
        assertThat(rascunho(conteudo(modulos, "29.90")).precoAvulso()).isEqualByComparingTo("29.90");
        assertThat(rascunho(conteudo(modulos, "997.00")).precoAvulso()).isEqualByComparingTo("997.00");
    }

    @Test
    void rn02PublicaSoComAprovacaoEMudancaNoPublicadoGeraNovaVersao() {
        Curso curso = rascunho(CursoDeExemplo.conteudo());
        assertThatThrownBy(() -> curso.aprovar(Instant.now())).isInstanceOf(ConflitoException.class);

        curso.pedirPublicacao(PAULO);
        assertThatThrownBy(() -> curso.atualizar(CursoDeExemplo.conteudo(), PAULO)).isInstanceOf(ConflitoException.class);
        curso.aprovar(Instant.now());

        assertThat(curso.status()).isEqualTo(StatusCurso.PUBLICADO);
        assertThat(curso.versao()).isEqualTo(1);
        assertThat(curso.atualizar(CursoDeExemplo.conteudo(), PAULO)).isEqualTo(Curso.Mudanca.NOVA_VERSAO);
        assertThat(curso.versao()).isEqualTo(2);
    }

    @Test
    void soODonoAltera() {
        Curso curso = rascunho(CursoDeExemplo.conteudo());

        assertThatThrownBy(() -> curso.atualizar(CursoDeExemplo.conteudo(), "outro-instrutor"))
                .isInstanceOf(AcessoNegadoException.class);
        assertThatThrownBy(() -> curso.pedirPublicacao("outro-instrutor")).isInstanceOf(AcessoNegadoException.class);
    }

    @Test
    void naoPublicadoSoEhVistoPeloDonoEPeloAdministrador() {
        Curso curso = rascunho(CursoDeExemplo.conteudo());

        assertThat(curso.visivelPara(PAULO, false)).isTrue();
        assertThat(curso.visivelPara("aluno", false)).isFalse();
        assertThat(curso.visivelPara(null, false)).isFalse();
        assertThat(curso.visivelPara("admin", true)).isTrue();
    }

    private static Curso rascunho(Conteudo conteudo) {
        return Curso.rascunho("curso", PAULO, "Paulo Mendes", conteudo, Instant.now());
    }

    private static Conteudo conteudo(List<Modulo> modulos, String preco) {
        return new Conteudo("Curso", "", "devops", Nivel.INICIANTE, new BigDecimal(preco), modulos);
    }
}
