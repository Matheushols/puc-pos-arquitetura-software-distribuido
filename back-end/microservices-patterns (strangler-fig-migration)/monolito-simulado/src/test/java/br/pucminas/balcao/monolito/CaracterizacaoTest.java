package br.pucminas.balcao.monolito;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Section 7.2: the recorded behaviour of the old code for 2,400 products. The translators of Catálogo and Estoque
 * replay the same file. Run with {@code BALCAO_GRAVAR=1} in the environment to record it again.
 */
class CaracterizacaoTest {

    private static final Path GRAVACAO =
            Path.of(System.getProperty("balcao.raiz"), "contratos", "caracterizacao", "produtos.csv");
    private static final int PRODUTOS = 2_400;
    private static final String CABECALHO = "ean;tp_controle;fl_receita;fl_fracionado;qt_por_caixa;qt_atual;vl_preco;"
            + "vende_no_site;paga_no_site;pede_receita;unidades;preco_de_venda";

    @Test
    void aGravacaoContinuaIgualAoCodigoAntigo() throws IOException {
        List<String> atual = comportamentoAtual();
        if (System.getenv("BALCAO_GRAVAR") != null) {
            Files.writeString(GRAVACAO, String.join("\n", atual) + "\n");
        }
        assertThat(Files.readAllLines(GRAVACAO)).isEqualTo(atual);
    }

    private static List<String> comportamentoAtual() {
        Random sorteio = new Random(1998);
        List<String> linhas = new ArrayList<>(List.of(CABECALHO));
        for (int i = 0; i < PRODUTOS; i++) {
            String controle = List.of("N", "N", "N", "A", "C").get(sorteio.nextInt(5));
            String receita = sorteio.nextBoolean() ? "S" : "N";
            String fracionado = sorteio.nextInt(4) == 0 ? "S" : "N";
            int porCaixa = List.of(1, 4, 10, 12, 30).get(sorteio.nextInt(5));
            BigDecimal quantidade = RegrasAntigas.quantidade(sorteio.nextInt(200), fracionado, porCaixa);
            BigDecimal preco = BigDecimal.valueOf(1 + sorteio.nextInt(5_000_000), 4);
            linhas.add(String.join(";", "%013d".formatted(i), controle, receita, fracionado, "" + porCaixa,
                    quantidade.toPlainString(), preco.toPlainString(), "" + RegrasAntigas.vendeNoSite(controle),
                    "" + RegrasAntigas.pagaNoSite(controle), "" + RegrasAntigas.pedeReceita(controle, receita),
                    "" + RegrasAntigas.unidades(quantidade, fracionado, porCaixa),
                    RegrasAntigas.precoDeVenda(preco).toPlainString()));
        }
        return linhas;
    }
}
