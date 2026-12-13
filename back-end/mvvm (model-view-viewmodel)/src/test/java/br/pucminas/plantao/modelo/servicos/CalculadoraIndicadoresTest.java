package br.pucminas.plantao.modelo.servicos;

import br.pucminas.plantao.modelo.dados.AtendimentoChamado;
import br.pucminas.plantao.modelo.dados.IndicadorCor;
import br.pucminas.plantao.modelo.dados.IndicadoresPlantao;
import br.pucminas.plantao.modelo.entidades.Cor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static br.pucminas.plantao.modelo.Exemplos.SEXTA;
import static br.pucminas.plantao.modelo.Exemplos.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CalculadoraIndicadoresTest {

    /** Section 16.4: who was called when. */
    static final List<AtendimentoChamado> NOITE_DE_SEXTA = List.of(
            chamado("P01", Cor.AMARELO, "19:02", "19:02", "19:02"),
            chamado("P02", Cor.VERDE, "19:05", "19:05", "19:05"),
            chamado("P04", Cor.LARANJA, "19:10", "19:10", "19:25"),
            chamado("P06", Cor.AMARELO, "19:20", "19:20", "19:27"),
            chamado("P03", Cor.VERDE, "19:08", "19:08", "19:52"),
            chamado("P09", Cor.AMARELO, "19:55", "19:55", "20:12"),
            chamado("P11", Cor.LARANJA, "20:15", "20:15", "20:37"),
            chamado("P08", Cor.LARANJA, "19:45", "20:20", "20:40"),
            chamado("P07", Cor.VERDE, "19:25", "19:25", "21:07"),
            chamado("P10", Cor.VERDE, "20:05", "20:05", "21:10"),
            chamado("P05", Cor.AZUL, "19:15", "19:15", "21:27"));

    @Test
    @DisplayName("T17: indicadores da noite da seção 16: 8 de 11 no prazo, 72,7%, laranja 0 de 3")
    void t17IndicadoresDaNoite() {
        IndicadoresPlantao indicadores = new CalculadoraIndicadores().calcular(SEXTA, NOITE_DE_SEXTA);

        assertThat(indicadores.atendidos()).isEqualTo(11);
        assertThat(indicadores.noPrazo()).isEqualTo(8);
        assertThat(indicadores.percentualNoPrazo()).isCloseTo(72.7, within(0.05));
        assertThat(indicadores.maiorEsperaMin()).isEqualTo(132);
        assertThat(indicadores.senhaDaMaiorEspera()).isEqualTo("P05");

        assertThat(daCor(indicadores, Cor.LARANJA)).satisfies(laranja -> {
            assertThat(laranja.atendidos()).isEqualTo(3);
            assertThat(laranja.noPrazo()).isZero();
            assertThat(laranja.esperaMediaMin()).isCloseTo(30.67, within(0.01));
        });
        assertThat(daCor(indicadores, Cor.AMARELO)).satisfies(amarelo -> {
            assertThat(amarelo.noPrazo()).isEqualTo(3);
            assertThat(amarelo.esperaMediaMin()).isEqualTo(8.0);
        });
        assertThat(daCor(indicadores, Cor.VERDE)).satisfies(verde -> {
            assertThat(verde.atendidos()).isEqualTo(4);
            assertThat(verde.esperaMediaMin()).isEqualTo(52.75);
        });
        assertThat(daCor(indicadores, Cor.AZUL).esperaMediaMin()).isEqualTo(132.0);
    }

    private static IndicadorCor daCor(IndicadoresPlantao indicadores, Cor cor) {
        return indicadores.porCor().stream().filter(i -> i.cor() == cor).findFirst().orElseThrow();
    }

    private static AtendimentoChamado chamado(String senha, Cor cor, String triagem, String entradaNaCor,
                                              String chamada) {
        return new AtendimentoChamado(senha, cor, as(triagem), as(entradaNaCor), as(chamada));
    }
}
