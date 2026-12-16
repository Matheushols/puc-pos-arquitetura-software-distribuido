package br.pucminas.bloco.casosdeuso.reserva;

import br.pucminas.bloco.casosdeuso.cobranca.PedidoEmissao;
import br.pucminas.bloco.casosdeuso.cobranca.SaidaEmissao;
import br.pucminas.bloco.casosdeuso.despesas.PedidoDespesa;
import br.pucminas.bloco.casosdeuso.despesas.SaidaDespesa;
import br.pucminas.bloco.casosdeuso.fechamento.PedidoFechamento;
import br.pucminas.bloco.casosdeuso.memoria.Cenario;
import br.pucminas.bloco.casosdeuso.memoria.Espiao;
import br.pucminas.bloco.casosdeuso.memoria.SaidaFechamentoEspia;
import br.pucminas.bloco.entidades.AreaComum;
import br.pucminas.bloco.entidades.Categoria;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.Dinheiro;
import br.pucminas.bloco.entidades.ReservaId;
import br.pucminas.bloco.entidades.StatusReserva;
import br.pucminas.bloco.entidades.UnidadeId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static br.pucminas.bloco.casosdeuso.memoria.Cenario.IPE;
import static br.pucminas.bloco.casosdeuso.memoria.Cenario.SINDICO;
import static org.assertj.core.api.Assertions.assertThat;

class CancelarReservaTest {

    private final Cenario cenario = new Cenario();
    private UnidadeId apartamento302;

    @BeforeEach
    void terca5DeJaneiroAs10h() {
        cenario.relogio.irPara("2027-01-05T10:00");
        apartamento302 = cenario.unidade("302").id();
    }

    @Test
    void cancelamentoSemCustoTiraATaxaDoProximoBoleto() {
        ReservaId reserva = reservar(LocalDate.of(2027, 1, 16));
        cenario.relogio.irPara("2027-01-13T23:00");

        RespostaCancelamento resposta = cancelar(reserva);

        assertThat(resposta.status()).isEqualTo(StatusReserva.CANCELADA_SEM_CUSTO);
        assertThat(resposta.taxaMantida()).isEqualTo(Dinheiro.ZERO);
        assertThat(cenario.cobrancas.itensPendentes(apartamento302)).isEmpty();
    }

    @Test
    void cancelamentoTardioMantemATaxa() {
        ReservaId reserva = reservar(LocalDate.of(2027, 1, 16));
        cenario.relogio.irPara("2027-01-14T01:00");

        RespostaCancelamento resposta = cancelar(reserva);

        assertThat(resposta.status()).isEqualTo(StatusReserva.CANCELADA_COM_TAXA);
        assertThat(resposta.taxaMantida()).isEqualTo(Dinheiro.de("150.00"));
        assertThat(cenario.cobrancas.itensPendentes(apartamento302)).hasSize(1);
    }

    @Test
    void taxaJaCobradaVoltaComoEstornoNoBoletoSeguinte() {
        ReservaId reserva = reservar(LocalDate.of(2027, 2, 20));
        Competencia janeiro = Competencia.de("2027-01");
        cenario.lancarDespesa().executar(new PedidoDespesa(SINDICO, IPE, janeiro, Categoria.PORTARIA, null,
                Dinheiro.de("8900.00")), Espiao.de(SaidaDespesa.class).saida());
        cenario.relogio.irPara("2027-02-01T06:00");
        cenario.fecharMesERatear().executar(new PedidoFechamento(SINDICO, IPE, janeiro), new SaidaFechamentoEspia());
        cenario.emitirCobrancas().executar(new PedidoEmissao(SINDICO, IPE, janeiro),
                Espiao.de(SaidaEmissao.class).saida());

        RespostaCancelamento resposta = cancelar(reserva);

        assertThat(resposta.estornoNoProximoBoleto()).isTrue();
        assertThat(cenario.cobrancas.itensPendentes(apartamento302)).singleElement()
                .satisfies(item -> assertThat(item.valor()).isEqualTo(Dinheiro.de("-150.00")));
    }

    private ReservaId reservar(LocalDate dia) {
        Espiao<SaidaReserva> espiao = Espiao.de(SaidaReserva.class);
        cenario.reservarAreaComum().executar(new PedidoReserva(Cenario.morador("302"), apartamento302,
                AreaComum.SALAO_FESTAS, dia), espiao.saida());
        return espiao.resposta(RespostaReserva.class).id();
    }

    private RespostaCancelamento cancelar(ReservaId reserva) {
        Espiao<SaidaCancelamento> espiao = Espiao.de(SaidaCancelamento.class);
        cenario.cancelarReserva().executar(new PedidoCancelamento(Cenario.morador("302"), reserva), espiao.saida());
        return espiao.resposta(RespostaCancelamento.class);
    }
}
