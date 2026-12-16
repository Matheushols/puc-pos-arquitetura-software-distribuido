package br.pucminas.bloco.casosdeuso.cobranca;

import br.pucminas.bloco.casosdeuso.memoria.Cenario;
import br.pucminas.bloco.casosdeuso.memoria.Espiao;
import br.pucminas.bloco.entidades.Cobranca;
import br.pucminas.bloco.entidades.Dinheiro;
import br.pucminas.bloco.entidades.StatusCobranca;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static br.pucminas.bloco.casosdeuso.memoria.Cenario.DEZEMBRO;
import static org.assertj.core.api.Assertions.assertThat;

class RegistrarPagamentoTest {

    private final Cenario cenario = CobrancaDoExemplo.dezembroCobrado();
    private final Cobranca do504 = cenario.cobrancas.daUnidadeNaCompetencia(cenario.unidade("504").id(), DEZEMBRO);

    @Test
    void t08Apartamento504PagaCom15DiasDeAtraso() {
        Espiao<SaidaPagamento> espiao = Espiao.de(SaidaPagamento.class);

        cenario.registrarPagamento().executar(pagamento(LocalDate.of(2027, 1, 20), "748.98"), espiao.saida());

        RespostaPagamento resposta = espiao.resposta(RespostaPagamento.class);
        assertThat(resposta.unidade()).isEqualTo("504");
        assertThat(resposta.diasDeAtraso()).isEqualTo(15);
        assertThat(resposta.multa()).isEqualTo(Dinheiro.de("14.61"));
        assertThat(resposta.juros()).isEqualTo(Dinheiro.de("3.65"));
        assertThat(resposta.status()).isEqualTo(StatusCobranca.PAGA_COM_ENCARGOS);
    }

    @Test
    void t09PagamentoNoVencimentoSemEncargos() {
        Espiao<SaidaPagamento> espiao = Espiao.de(SaidaPagamento.class);

        cenario.registrarPagamento().executar(pagamento(LocalDate.of(2027, 1, 5), "730.72"), espiao.saida());

        assertThat(espiao.resposta(RespostaPagamento.class).status()).isEqualTo(StatusCobranca.PAGA);
    }

    @Test
    void t10WebhookRepetidoRegistraUmPagamento() {
        cenario.registrarPagamento().executar(pagamento(LocalDate.of(2027, 1, 20), "748.98"),
                Espiao.de(SaidaPagamento.class).saida());
        Espiao<SaidaPagamento> repetido = Espiao.de(SaidaPagamento.class);

        cenario.registrarPagamento().executar(pagamento(LocalDate.of(2027, 1, 21), "749.22"), repetido.saida());

        assertThat(repetido.metodo()).isEqualTo("cobrancaJaPaga");
        assertThat(do504.pagoEm()).isEqualTo(LocalDate.of(2027, 1, 20));
        assertThat(do504.valorPago()).isEqualTo(Dinheiro.de("748.98"));
    }

    @Test
    void valorDiferenteDoDevidoEhRecusado() {
        Espiao<SaidaPagamento> espiao = Espiao.de(SaidaPagamento.class);

        cenario.registrarPagamento().executar(pagamento(LocalDate.of(2027, 1, 20), "730.72"), espiao.saida());

        assertThat(espiao.metodo()).isEqualTo("pagamentoDivergente");
        assertThat(espiao.argumento(0)).isEqualTo(Dinheiro.de("748.98"));
        assertThat(do504.estaPaga()).isFalse();
    }

    @Test
    void boletoDesconhecido() {
        Espiao<SaidaPagamento> espiao = Espiao.de(SaidaPagamento.class);

        cenario.registrarPagamento().executar(new PedidoPagamento("999", LocalDate.of(2027, 1, 5),
                Dinheiro.de("1.00")), espiao.saida());

        assertThat(espiao.metodo()).isEqualTo("naoEncontrado");
    }

    private PedidoPagamento pagamento(LocalDate dia, String valor) {
        return new PedidoPagamento(do504.nossoNumero(), dia, Dinheiro.de(valor));
    }
}
