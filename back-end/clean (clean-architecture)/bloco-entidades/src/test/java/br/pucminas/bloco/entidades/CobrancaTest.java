package br.pucminas.bloco.entidades;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CobrancaTest {

    private static final LocalDate VENCIMENTO = LocalDate.of(2027, 1, 5);
    private final PoliticaEncargos politica = PoliticaEncargos.codigoCivil();

    @Test
    void t08PagamentoCom15DiasDeAtraso() {
        Cobranca cobranca = cotaDoTipo();
        LocalDate pagamento = LocalDate.of(2027, 1, 20);

        Encargos encargos = cobranca.encargosEm(pagamento, politica);
        cobranca.registrarPagamento(pagamento, Dinheiro.de("748.98"), politica);

        assertThat(encargos.diasDeAtraso()).isEqualTo(15);
        assertThat(encargos.multa()).isEqualTo(Dinheiro.de("14.61"));
        assertThat(encargos.juros()).isEqualTo(Dinheiro.de("3.65"));
        assertThat(cobranca.status()).isEqualTo(StatusCobranca.PAGA_COM_ENCARGOS);
        assertThat(cobranca.valorPago()).isEqualTo(Dinheiro.de("748.98"));
    }

    @Test
    void t09PagamentoNoVencimentoNaoTemEncargos() {
        Cobranca cobranca = cotaDoTipo();

        cobranca.registrarPagamento(VENCIMENTO, Dinheiro.de("730.72"), politica);

        assertThat(cobranca.status()).isEqualTo(StatusCobranca.PAGA);
        assertThat(cobranca.encargos()).isEqualTo(Encargos.NENHUM);
    }

    @Test
    void segundoPagamentoEhRecusado() {
        Cobranca cobranca = cotaDoTipo();
        cobranca.registrarPagamento(VENCIMENTO, Dinheiro.de("730.72"), politica);

        assertThatThrownBy(() -> cobranca.registrarPagamento(VENCIMENTO, Dinheiro.de("730.72"), politica))
                .isInstanceOf(CobrancaJaPaga.class);
    }

    @Test
    void pagamentoDiferenteDoDevidoEhRecusado() {
        Cobranca cobranca = cotaDoTipo();

        assertThatThrownBy(() -> cobranca.registrarPagamento(LocalDate.of(2027, 1, 20), Dinheiro.de("730.72"),
                politica)).isInstanceOfSatisfying(PagamentoDivergente.class,
                e -> assertThat(e.devido()).isEqualTo(Dinheiro.de("748.98")));
    }

    @Test
    void vencidaSoDepoisDoDiaDoVencimento() {
        Cobranca cobranca = cotaDoTipo();

        assertThat(cobranca.statusEm(VENCIMENTO)).isEqualTo(StatusCobranca.EMITIDA);
        assertThat(cobranca.statusEm(VENCIMENTO.plusDays(1))).isEqualTo(StatusCobranca.VENCIDA);
    }

    @Test
    void itensAdicionaisEntramNoTotalENosEncargos() {
        Unidade unidade = Exemplo.unidade("302", "1/28");
        Reserva reserva = Reserva.solicitar(ReservaId.novo(), unidade, AreaComum.SALAO_FESTAS,
                LocalDate.of(2027, 1, 16), LocalDate.of(2027, 1, 5), TempoDoExemplo.agora());
        Cobranca cobranca = Cobranca.emitir(CobrancaId.novo(), new Cota(unidade.id(), Dinheiro.de("730.72")),
                Competencia.de("2027-01"), List.of(ItemAdicional.taxaDeReserva(reserva)), LocalDate.of(2027, 2, 5));

        assertThat(cobranca.total()).isEqualTo(Dinheiro.de("880.72"));
        assertThat(cobranca.adicionais().getFirst().descricao())
                .isEqualTo("Reserva: Salão de festas em 16/01/2027");
    }

    @Test
    void multaAcimaDoLimiteLegalNaoEhAceita() {
        assertThatThrownBy(() -> new PoliticaEncargos(new java.math.BigDecimal("10"), java.math.BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Cobranca cotaDoTipo() {
        return Cobranca.emitir(CobrancaId.novo(), new Cota(UnidadeId.novo(), Dinheiro.de("730.72")),
                Exemplo.DEZEMBRO, List.of(), VENCIMENTO);
    }
}
