package br.pucminas.balcao.estoque.legado;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class TradutorDoEstoqueTest {

    private final ObjectMapper json = new ObjectMapper();

    @Test
    void t02DuasCaixasDeDezSaoVinteUnidades() {
        int porCaixa = TradutorDoEstoque.unidadesPorCaixa(
                json.valueToTree(Map.of("fl_fracionado", "S", "qt_por_caixa", 10)));
        assertThat(TradutorDoEstoque.unidades(new BigDecimal("2.0000"), porCaixa)).isEqualTo(20);
    }

    @Test
    void caracterizacaoIgualAoMonolitoNos2400Produtos() throws IOException {
        List<String> linhas = Files.readAllLines(
                Path.of(System.getProperty("balcao.raiz"), "contratos", "caracterizacao", "produtos.csv"));
        assertThat(linhas).hasSize(2_401);
        for (String linha : linhas.subList(1, linhas.size())) {
            String[] c = linha.split(";");
            int porCaixa = TradutorDoEstoque.unidadesPorCaixa(
                    json.valueToTree(Map.of("fl_fracionado", c[3], "qt_por_caixa", Integer.parseInt(c[4]))));
            assertThat(TradutorDoEstoque.unidades(new BigDecimal(c[5]), porCaixa)).as(linha)
                    .isEqualTo(Integer.parseInt(c[10]));
        }
    }
}
