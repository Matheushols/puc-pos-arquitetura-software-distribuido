package br.pucminas.balcao.catalogo.legado;

import br.pucminas.balcao.catalogo.busca.ClasseDispensacao;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TradutorDoProdutoTest {

    @Test
    void t01NormalComReceitaEReceitaSimples() {
        assertThat(TradutorDoProduto.classe("N", "S")).isEqualTo(ClasseDispensacao.RECEITA_SIMPLES);
    }

    @Test
    void codigoDesconhecidoFicaForaDoApp() {
        assertThat(TradutorDoProduto.classe("X", "N").vendivelPeloApp()).isFalse();
    }

    @Test
    void caracterizacaoIgualAoMonolitoNos2400Produtos() throws IOException {
        List<String> linhas = Files.readAllLines(
                Path.of(System.getProperty("balcao.raiz"), "contratos", "caracterizacao", "produtos.csv"));
        assertThat(linhas).hasSize(2_401);
        for (String linha : linhas.subList(1, linhas.size())) {
            String[] c = linha.split(";");
            ClasseDispensacao classe = TradutorDoProduto.classe(c[1], c[2]);
            assertThat(List.of("" + classe.vendivelPeloApp(), "" + classe.pagaPeloApp(), "" + classe.exigeReceita(),
                    TradutorDoProduto.preco(new BigDecimal(c[6])).toPlainString()))
                    .as(linha).containsExactly(c[7], c[8], c[9], c[11]);
        }
    }
}
