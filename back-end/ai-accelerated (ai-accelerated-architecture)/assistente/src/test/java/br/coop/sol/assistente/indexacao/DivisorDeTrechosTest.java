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
    void tabelaLongaViraUmTrechoPorLinhaComOCabecalho() {
        StringBuilder tabela = new StringBuilder("# Glossário\n\nTermos.\n\n| Termo | Significado |\n|---|---|\n");
        for (int i = 0; i < 100; i++) {
            tabela.append("| termo").append(i).append(" | significado |\n");
        }

        List<Trecho> trechos = dividir(tabela.toString());

        assertThat(trechos).hasSize(101).extracting(Trecho::texto)
                .contains("Termos.", "| Termo | Significado |\n|---|---|\n| termo42 | significado |");
    }

    @Test
    void tabelaCurtaFicaInteira() {
        assertThat(dividir("# X\n\n| a | b |\n|---|---|\n| 1 | 2 |\n| 3 | 4 |\n")).hasSize(1);
    }

    @Test
    void textoLongoEhDivididoSemPerderLinhas() {
        String linha = "palavra ".repeat(20).strip();
        List<Trecho> trechos = dividir("# X\n\n" + (linha + "\n").repeat(12));

        assertThat(trechos).hasSizeGreaterThan(1)
                .allSatisfy(t -> assertThat(t.texto().length()).isLessThanOrEqualTo(DivisorDeTrechos.TAMANHO_MAXIMO));
        assertThat(trechos.stream().flatMap(t -> t.texto().lines()).filter(linha::equals)).hasSize(12);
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
