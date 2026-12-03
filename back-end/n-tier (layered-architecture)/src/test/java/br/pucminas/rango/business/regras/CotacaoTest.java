package br.pucminas.rango.business.regras;

import org.junit.jupiter.api.Test;

import static br.pucminas.rango.DadosDeTeste.dinheiro;
import static org.assertj.core.api.Assertions.assertThat;

class CotacaoTest {

    @Test
    void totalDoExemploDaEspecificacao() {
        Cotacao cotacao = Cotacao.calcular(dinheiro("86.30"), dinheiro("10.20"), dinheiro("8.63"));

        assertThat(cotacao.total()).isEqualByComparingTo("87.87");
        assertThat(cotacao.trocoPara(dinheiro("100.00"))).isEqualByComparingTo("12.13");
    }

    @Test
    void totalNuncaFicaNegativo() {
        assertThat(Cotacao.calcular(dinheiro("10.00"), dinheiro("0.00"), dinheiro("15.00")).total())
                .isEqualByComparingTo("0.00");
    }

    @Test
    void semValorEntregueNaoHaTroco() {
        assertThat(Cotacao.calcular(dinheiro("10.00"), dinheiro("5.00"), dinheiro("0.00")).trocoPara(null)).isNull();
    }
}
