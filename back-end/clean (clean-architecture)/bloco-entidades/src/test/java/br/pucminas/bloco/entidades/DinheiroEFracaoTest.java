package br.pucminas.bloco.entidades;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DinheiroEFracaoTest {

    @Test
    void t01FracoesDoIpeAmareloSomamUm() {
        var fracoes = Exemplo.unidadesDoIpe().stream().map(Unidade::fracao).toList();

        assertThat(FracaoIdeal.somar(fracoes)).isEqualTo(Razao.UM);
        FracaoIdeal.exigirSomaUm(fracoes);
    }

    @Test
    void t02FracoesSomando27Avos28SaoRecusadas() {
        var fracoes = Exemplo.unidadesDoIpe().stream().map(Unidade::fracao).skip(1).toList();

        assertThatThrownBy(() -> FracaoIdeal.exigirSomaUm(fracoes))
                .isInstanceOfSatisfying(FracoesInvalidas.class,
                        e -> assertThat(e.soma()).isEqualTo(new Razao(27, 28)));
    }

    @Test
    void fracaoGuardaAFormaDaConvencaoMasComparaPelaRazao() {
        FracaoIdeal cobertura = FracaoIdeal.de("2/28");

        assertThat(cobertura).hasToString("2/28");
        assertThat(cobertura.razao()).isEqualTo(new Razao(1, 14));
    }

    @Test
    void fracaoAplicadaNuncaFicaAbaixoDoValorExato() {
        Dinheiro parte = FracaoIdeal.de("1/28").aplicarA(Dinheiro.de("20460.00"));

        assertThat(parte.valor()).isGreaterThan(new BigDecimal("730.7142857142"));
        assertThat(parte.arredondadoParaCima()).isEqualTo(Dinheiro.de("730.72"));
    }

    @Test
    void valoresIguaisComEscalasDiferentesSaoIguais() {
        assertThat(new Dinheiro(new BigDecimal("730.7"))).isEqualTo(Dinheiro.de("730.70"));
        assertThat(Dinheiro.somar(List.of(Dinheiro.de("0.10"), Dinheiro.de("0.02")).stream()))
                .isEqualTo(Dinheiro.de("0.12"));
    }

    @Test
    void fracaoMaiorQueUmNaoExiste() {
        assertThatThrownBy(() -> FracaoIdeal.de("29/28")).isInstanceOf(IllegalArgumentException.class);
    }
}
