package br.pucminas.chave.financeiro.dominio;

import br.pucminas.chave.comum.Competencia;
import br.pucminas.chave.comum.Dinheiro;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CobrancaTest {

    private final Cobranca marcoDe2028 = Cobranca.doAluguel(ContratoDoExemplo.projecaoComReajusteESaida(),
            Competencia.de("2028-03"));

    @Test
    void cobrancaDeMarcoVenceEmDezDeAbril() {
        assertThat(marcoDe2028.valor()).isEqualTo(Dinheiro.de("2926.00"));
        assertThat(marcoDe2028.vencimento()).isEqualTo(LocalDate.of(2028, 4, 10));
    }

    @Test
    void t11OitoDiasDeAtrasoSobre2926() {
        LocalDate pagamento = LocalDate.of(2028, 4, 18);

        EncargosAtraso encargos = marcoDe2028.encargosEm(pagamento);

        assertThat(encargos.multa()).isEqualTo(Dinheiro.de("292.60"));
        assertThat(encargos.juros()).isEqualTo(Dinheiro.de("7.80"));
        assertThat(marcoDe2028.totalDevidoEm(pagamento)).isEqualTo(Dinheiro.de("3226.40"));
    }

    @Test
    void pagamentoAtrasadoFicaPagoComEncargos() {
        var pagamento = marcoDe2028.registrarPagamento(LocalDate.of(2028, 4, 18), Dinheiro.de("3226.40"));

        assertThat(marcoDe2028.status()).isEqualTo(StatusCobranca.PAGA_COM_ENCARGOS);
        assertThat(pagamento.valorPago()).isEqualTo(Dinheiro.de("3226.40"));
    }

    @Test
    void pagamentoNoVencimentoNaoTemEncargos() {
        marcoDe2028.registrarPagamento(LocalDate.of(2028, 4, 10), Dinheiro.de("2926.00"));

        assertThat(marcoDe2028.status()).isEqualTo(StatusCobranca.PAGA);
    }

    @Test
    void valorDiferenteDoDevidoEhRecusado() {
        assertThatThrownBy(() -> marcoDe2028.registrarPagamento(LocalDate.of(2028, 4, 18), Dinheiro.de("2926.00")))
                .isInstanceOf(ValorPagoDiferenteDoDevido.class);
    }

    @Test
    void cobrancaPagaNaoEhPagaDeNovo() {
        marcoDe2028.registrarPagamento(LocalDate.of(2028, 4, 10), Dinheiro.de("2926.00"));

        assertThatThrownBy(() -> marcoDe2028.registrarPagamento(LocalDate.of(2028, 4, 10), Dinheiro.de("2926.00")))
                .isInstanceOf(CobrancaJaPaga.class);
    }

    @Test
    void ficaVencidaSoDepoisDoDiaDoVencimento() {
        assertThat(marcoDe2028.marcarVencidaSePassou(LocalDate.of(2028, 4, 10))).isFalse();
        assertThat(marcoDe2028.marcarVencidaSePassou(LocalDate.of(2028, 4, 11))).isTrue();
    }
}
