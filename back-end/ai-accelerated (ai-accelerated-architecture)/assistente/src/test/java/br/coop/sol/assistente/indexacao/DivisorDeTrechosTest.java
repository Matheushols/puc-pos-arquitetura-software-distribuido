package br.coop.sol.assistente.indexacao;

import br.coop.sol.assistente.documentos.Documento;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DivisorDeTrechosTest {

    @Test
    void cadaSecaoViraUmTrechoComOTituloDoDocumento() {
        List<Trecho> trechos = dividir("---\norigem: verificado\n---\n# Regras\n\nTexto.\n\n### RN01: a\n\nUm.\n\n### RN02: b\n\nDois.\n");

        assertThat(trechos).extracting(Trecho::secao).containsExactly("Introdução", "RN01: a", "RN02: b");
        assertThat(trechos.get(1).comContexto()).isEqualTo("Regras - RN01: a\nUm.");
    }

    @Test
    void tabelaLongaRepeteOCabecalhoEmCadaParteENaoPerdeLinhas() {
        StringBuilder tabela = new StringBuilder("# Glossário\n\n| Termo | Significado |\n|---|---|\n");
        for (int i = 0; i < 100; i++) {
            tabela.append("| termo").append(i).append(" | ").append("x".repeat(40)).append(" |\n");
        }

        List<Trecho> trechos = dividir(tabela.toString());

        assertThat(trechos).hasSizeGreaterThan(2).allSatisfy(trecho -> {
            assertThat(trecho.texto()).startsWith("| Termo | Significado |\n|---|---|\n| termo");
            assertThat(trecho.texto().length()).isLessThanOrEqualTo(DivisorDeTrechos.TAMANHO_MAXIMO + 100);
        });
        String tudo = String.join("\n", trechos.stream().map(Trecho::texto).toList());
        for (int i = 0; i < 100; i++) {
            assertThat(tudo).contains("| termo" + i + " |");
        }
    }

    @Test
    void alternativasDeUmaAdrLevamADecisaoJunto() {
        List<Trecho> trechos = dividir("# ADR\n\n## Alternativas\n\n- Kafka\n\n## Decisão\n\nSem broker.\n");

        assertThat(trechos.getFirst().texto()).contains("- Kafka").contains("Decisão tomada: Sem broker.");
        assertThat(trechos.getLast().texto()).isEqualTo("Sem broker.");
    }

    private static List<Trecho> dividir(String conteudo) {
        return DivisorDeTrechos.dividir(Documento.ler("docs/teste.md", conteudo));
    }
}
