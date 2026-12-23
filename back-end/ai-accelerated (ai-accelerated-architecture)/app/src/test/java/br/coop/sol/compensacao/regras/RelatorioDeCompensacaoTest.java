package br.coop.sol.compensacao.regras;

import br.coop.sol.plataforma.erros.RegraViolada;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Section 20: format and totals are checked before anything is written. */
class RelatorioDeCompensacaoTest {

    @Test
    void leOFormatoDaDistribuidora() {
        RelatorioDeCompensacao relatorio = RelatorioDeCompensacao.ler("""
                COMPENSACAO;Norte Energia;2027-04
                UC;UC-1;120.45;0.00
                UC;UC-2;10;5.5
                TOTAL;2;130.45
                """);

        assertThat(relatorio.distribuidora()).isEqualTo("Norte Energia");
        assertThat(relatorio.mes()).isEqualTo(YearMonth.of(2027, 4));
        assertThat(relatorio.linhas()).hasSize(2).first().satisfies(linha -> {
            assertThat(linha.numeroUc()).isEqualTo("UC-1");
            assertThat(linha.compensadoKwh()).isEqualTo(new BigDecimal("120.45"));
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "COMPENSACAO;D;2027-04\nUC;UC-1;10;0\n",
            "COMPENSACAO;D;2027-13\nTOTAL;0;0",
            "COMPENSACAO;D;2027-04\nUC;UC-1;10;0\nTOTAL;1;11",
            "COMPENSACAO;D;2027-04\nUC;UC-1;10;0\nTOTAL;2;10",
            "COMPENSACAO;D;2027-04\nUC;UC-1;-10;0\nTOTAL;1;-10",
            "COMPENSACAO;D;2027-04\nUC;UC-1;10,5;0\nTOTAL;1;10.5",
            "COMPENSACAO;D;2027-04\nUC;UC-1;10;0\nUC;UC-1;10;0\nTOTAL;2;20"})
    void recusaArquivoTruncadoOuAdulterado(String conteudo) {
        assertThatThrownBy(() -> RelatorioDeCompensacao.ler(conteudo))
                .isInstanceOfSatisfying(RegraViolada.class,
                        erro -> assertThat(erro.tipo()).isEqualTo("relatorio-invalido"));
    }
}
