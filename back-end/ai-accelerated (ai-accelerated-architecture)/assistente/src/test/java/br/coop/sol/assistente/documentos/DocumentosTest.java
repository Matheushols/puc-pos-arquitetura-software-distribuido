package br.coop.sol.assistente.documentos;

import br.coop.sol.assistente.DocumentosDoRepositorio;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/** What keeps a document out of main: personal data and drafts nobody reviewed (sections 6.4 and 13.3). */
class DocumentosTest {

    private static final PastaDeDocumentos DOCS = DocumentosDoRepositorio.PASTA;

    /** A08, over the real files: every one of them, the prompts and the YAML included. */
    @Test
    void a08NenhumDadoPessoalEmDocs() throws IOException {
        for (Path arquivo : DOCS.arquivos()) {
            assertThat(DadosPessoais.encontrados(Files.readString(arquivo))).as(DOCS.caminho(arquivo)).isEmpty();
        }
    }

    @ParameterizedTest
    @CsvSource({"CPF da Cida: 529.982.247-25, CPF", "cpf 52998224725 no texto, CPF",
            "escreva para cida@exemplo.com.br, e-mail", "ligue (38) 99999-1234, telefone",
            "ligue 38 3222-1234, telefone", "+55 38 99999-1234, telefone"})
    void a08DadoPessoalEhBarrado(String texto, String tipo) {
        assertThat(DadosPessoais.encontrados(texto)).contains(tipo);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Lei 14.300/2022", "07/01/2023", "240.900 kWh", "R$ 73.440 por mês", "2027-04-14",
            "ADR-SOL-01", "qwen2.5-coder:7b", "de 3.200 a 40.000 assinantes", "UC-0001-EXEMPLO"})
    void numerosDoDominioNaoSaoDadosPessoais(String texto) {
        assertThat(DadosPessoais.encontrados(texto)).isEmpty();
    }

    /** The prompts record what was asked, so they are the only documents without a label. */
    @Test
    void todoDocumentoTemRotuloERevisorENenhumEhRascunho() {
        assertThat(DOCS.markdown()).filteredOn(d -> !d.caminho().startsWith("docs/pedidos/")).isNotEmpty()
                .allSatisfy(documento -> {
                    assertThat(documento.rotulo()).as(documento.caminho()).isPresent()
                            .get().isNotEqualTo(Rotulo.IA_RASCUNHO);
                    assertThat(documento.informa("revisado-por")).as(documento.caminho()).isTrue();
                });
    }

    /** Section 15.2: what was asked to the AI is kept, and "verificado" says by what. */
    @Test
    void pedidoEVerificacaoCitadosExistem() {
        assertThat(DOCS.markdown()).filteredOn(d -> d.rotulo().isPresent()).allSatisfy(documento -> {
            assertThat(Path.of("..", documento.cabecalho().get("pedido").toString())).exists();
            if (documento.rotulo().orElseThrow() == Rotulo.VERIFICADO) {
                assertThat(documento.informa("verificacao")).as(documento.caminho()).isTrue();
            }
        });
    }

    @Test
    void indiceNaoTemPedidosPropostasNemAvaliacao() {
        assertThat(DOCS.indexaveis()).extracting(Documento::caminho)
                .contains("docs/dominio/regras.md", "docs/adr/adr-sol-01.md", "docs/casos-de-uso/uc09.md")
                .noneMatch(caminho -> caminho.contains("pedidos") || caminho.contains("propostas"));
    }
}
