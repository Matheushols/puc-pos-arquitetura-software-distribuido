package br.pucminas.despacha.nucleo.cotacao;

import br.pucminas.despacha.nucleo.erros.PacoteForaDosLimitesException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CalculadoraPesoTest {

    private final CalculadoraPeso calculadora = new CalculadoraPeso(ParametrosCotacao.padrao());

    @Test
    void kitDePresentesPesaMaisDoQueOcupa() { // T01
        assertThat(calculadora.calcular(solicitacao(30, 20, 15, "1.80")))
                .isEqualTo(new PesoCalculado(new BigDecimal("1.50"), new BigDecimal("2.00")));
    }

    @Test
    void caixaGrandeELeveECobradaPeloVolume() { // T02
        assertThat(calculadora.calcular(solicitacao(40, 30, 30, "2.00")))
                .isEqualTo(new PesoCalculado(new BigDecimal("6.00"), new BigDecimal("6.00")));
    }

    @Test
    void arredondaParaCimaNoProximoMeioQuilo() { // T03
        assertThat(calculadora.pesoTaxado(new BigDecimal("2.01"), new BigDecimal("1.00"))).isEqualTo(new BigDecimal("2.50"));
        assertThat(calculadora.pesoTaxado(new BigDecimal("2.50"), new BigDecimal("1.00"))).isEqualTo(new BigDecimal("2.50"));
        assertThat(calculadora.pesoTaxado(new BigDecimal("0.10"), new BigDecimal("0.02"))).isEqualTo(new BigDecimal("0.50"));
    }

    @Test
    void pesoCubadoComDuasCasas() {
        assertThat(calculadora.pesoCubado(10, 10, 10)).isEqualTo(new BigDecimal("0.17"));
    }

    @Test
    void recusaPesoForaDosLimitesGerais() { // T04
        assertThatThrownBy(() -> calculadora.calcular(solicitacao(30, 20, 15, "31")))
                .isInstanceOf(PacoteForaDosLimitesException.class);
        assertThatThrownBy(() -> calculadora.calcular(solicitacao(30, 20, 15, "0")))
                .isInstanceOf(PacoteForaDosLimitesException.class);
        assertThat(calculadora.calcular(solicitacao(30, 20, 15, "30")).pesoTaxadoKg()).isEqualTo(new BigDecimal("30.00"));
    }

    @Test
    void recusaLadoForaDeUmACemCmEValorNaoPositivo() {
        assertThatThrownBy(() -> calculadora.calcular(solicitacao(0, 20, 15, "1")))
                .isInstanceOf(PacoteForaDosLimitesException.class).hasMessage("Cada lado precisa ter entre 1 e 100 cm.");
        assertThatThrownBy(() -> calculadora.calcular(solicitacao(101, 20, 15, "1")))
                .isInstanceOf(PacoteForaDosLimitesException.class);
        assertThatThrownBy(() -> calculadora.calcular(new SolicitacaoCotacao("40140110", BigDecimal.ZERO, 10, 10, 10,
                BigDecimal.ONE))).hasMessage("O valor do pedido precisa ser maior que zero.");
    }

    static SolicitacaoCotacao solicitacao(int comprimento, int largura, int altura, String peso) {
        return new SolicitacaoCotacao("40140110", new BigDecimal("249.90"), comprimento, largura, altura, new BigDecimal(peso));
    }
}
