package br.coop.sol.assistente.avaliacao;

import br.coop.sol.assistente.DocumentosDoRepositorio;
import br.coop.sol.assistente.avaliacao.ConjuntoDeAvaliacao.Questao;
import br.coop.sol.assistente.documentos.Documento;
import br.coop.sol.assistente.perguntas.Fonte;
import br.coop.sol.assistente.perguntas.Perguntas.Resposta;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** The ruler has to be right before it measures the model. */
class ConjuntoDeAvaliacaoTest {

    private static final ConjuntoDeAvaliacao CONJUNTO = Avaliacao.conjunto(DocumentosDoRepositorio.PASTA);

    @Test
    void tem30PerguntasDeIdsDiferentes() {
        assertThat(CONJUNTO.perguntas()).hasSize(30).extracting(Questao::id).doesNotHaveDuplicates();
    }

    @Test
    void documentosEsperadosExistemNoIndice() {
        List<String> indexados = DocumentosDoRepositorio.PASTA.indexaveis().stream().map(Documento::caminho).toList();

        assertThat(CONJUNTO.perguntas()).filteredOn(q -> q.documentos() != null).allSatisfy(questao -> {
            assertThat(indexados).containsAll(questao.documentos());
            assertThat(questao.deveConter()).as(questao.id()).isNotEmpty();
        });
    }

    @Test
    void acertoExigeOFatoEODocumento() {
        Questao questao = new Questao("X", "?", "", List.of("docs/a.md"), List.of("75 ?%", "transicao"));

        assertThat(questao.acertou(resposta("São 75% na transição [1].", "docs/a.md"))).isTrue();
        assertThat(questao.acertou(resposta("São 60% na transição [1].", "docs/a.md"))).isFalse();
        assertThat(questao.acertou(resposta("São 75% na transição [1].", "docs/b.md"))).isFalse();
        assertThat(questao.acertou(new Resposta("não encontrei", false, List.of()))).isFalse();
    }

    @Test
    void perguntaSemDocumentoExigeNaoEncontrei() {
        Questao questao = new Questao("X", "?", "", null, null);

        assertThat(questao.acertou(new Resposta("não encontrei", false, List.of()))).isTrue();
        assertThat(questao.acertou(resposta("Azul [1].", "docs/a.md"))).isFalse();
    }

    private static Resposta resposta(String texto, String arquivo) {
        return new Resposta(texto, true, List.of(new Fonte(1, arquivo, "", "")));
    }
}
