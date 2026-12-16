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
import br.pucminas.bloco.entidades.Cobranca;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.Dinheiro;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static br.pucminas.bloco.casosdeuso.memoria.Cenario.DEZEMBRO;
import static br.pucminas.bloco.casosdeuso.memoria.Cenario.IPE;
import static br.pucminas.bloco.casosdeuso.memoria.Cenario.SINDICO;
import static org.assertj.core.api.Assertions.assertThat;

class ReservarAreaComumTest {

    private static final LocalDate SABADO = LocalDate.of(2027, 1, 16);
    private final Cenario cenario = new Cenario();

    @BeforeEach
    void terca5DeJaneiroAs10h() {
        cenario.relogio.irPara("2027-01-05T10:00");
    }

    @Test
    void duasFamiliasUmSabado() {
        Espiao<SaidaReserva> do302 = reservar("302", AreaComum.SALAO_FESTAS, SABADO);
        Espiao<SaidaReserva> do1101 = reservar("1101", AreaComum.SALAO_FESTAS, SABADO);

        RespostaReserva confirmada = do302.resposta(RespostaReserva.class);
        assertThat(confirmada.taxa()).isEqualTo(Dinheiro.de("150.00"));
        assertThat(do1101.metodo()).isEqualTo("areaIndisponivel");
        assertThat(do1101.argumento(2)).isEqualTo(List.of(LocalDate.of(2027, 1, 17), LocalDate.of(2027, 1, 23)));
    }

    @Test
    void t12InadimplenteReservaOSalao() {
        cenario.relogio.irPara("2027-01-01T06:00");
        cenario.fecharMesERatear().executar(new PedidoFechamento(SINDICO, IPE, DEZEMBRO), new SaidaFechamentoEspia());
        cenario.emitirCobrancas().executar(new PedidoEmissao(SINDICO, IPE, DEZEMBRO),
                Espiao.de(SaidaEmissao.class).saida());
        cenario.relogio.irPara("2027-01-06T09:00");
        assertThat(cenario.cobrancas.emAberto(IPE)).anyMatch(c -> c.vencidaEm(cenario.relogio.hoje()));

        Espiao<SaidaReserva> espiao = reservar("504", AreaComum.SALAO_FESTAS, SABADO);

        assertThat(espiao.metodo()).isEqualTo("apresentar");                                          // RN09
    }

    @Test
    void t13ReservaCom2DiasDeAntecedencia() {
        Espiao<SaidaReserva> espiao = reservar("302", AreaComum.CHURRASQUEIRA, LocalDate.of(2027, 1, 7));

        assertThat(espiao.metodo()).isEqualTo("antecedenciaInvalida");
    }

    @Test
    void t15SegundaReservaDoSalaoNoMesmoMesPelaMesmaUnidade() {
        reservar("302", AreaComum.SALAO_FESTAS, SABADO);

        Espiao<SaidaReserva> segunda = reservar("302", AreaComum.SALAO_FESTAS, LocalDate.of(2027, 1, 30));

        assertThat(segunda.metodo()).isEqualTo("limiteMensalAtingido");
        assertThat(segunda.argumento(1)).isEqualTo(YearMonth.of(2027, 1));
    }

    @Test
    void outraAreaNoMesmoMesEhPermitida() {
        reservar("302", AreaComum.SALAO_FESTAS, SABADO);

        assertThat(reservar("302", AreaComum.CHURRASQUEIRA, LocalDate.of(2027, 1, 30)).metodo())
                .isEqualTo("apresentar");
    }

    @Test
    void t18TaxaDeReservaEntraNoProximoBoleto() {
        reservar("302", AreaComum.SALAO_FESTAS, SABADO);
        Competencia janeiro = Competencia.de("2027-01");
        cenario.lancarDespesa().executar(new PedidoDespesa(SINDICO, IPE, janeiro, Categoria.PORTARIA, null,
                Dinheiro.de("8900.00")), Espiao.de(SaidaDespesa.class).saida());

        cenario.relogio.irPara("2027-02-01T06:00");
        cenario.fecharMesERatear().executar(new PedidoFechamento(SINDICO, IPE, janeiro), new SaidaFechamentoEspia());
        cenario.emitirCobrancas().executar(new PedidoEmissao(SINDICO, IPE, janeiro),
                Espiao.de(SaidaEmissao.class).saida());

        Cobranca do302 = cenario.cobrancas.daUnidadeNaCompetencia(cenario.unidade("302").id(), janeiro);
        Cobranca do301 = cenario.cobrancas.daUnidadeNaCompetencia(cenario.unidade("301").id(), janeiro);
        assertThat(do302.vencimento()).isEqualTo(LocalDate.of(2027, 2, 5));
        assertThat(do302.adicionais()).singleElement()
                .satisfies(item -> assertThat(item.valor()).isEqualTo(Dinheiro.de("150.00")));
        assertThat(do302.total()).isEqualTo(do301.total().mais(Dinheiro.de("150.00")));
        assertThat(cenario.cobrancas.itensPendentes(cenario.unidade("302").id())).isEmpty();
    }

    @Test
    void condominoNaoReservaPorOutraUnidade() {
        Espiao<SaidaReserva> espiao = Espiao.de(SaidaReserva.class);

        cenario.reservarAreaComum().executar(new PedidoReserva(Cenario.morador("302"), cenario.unidade("1101").id(),
                AreaComum.SALAO_FESTAS, SABADO), espiao.saida());

        assertThat(espiao.metodo()).isEqualTo("acessoNegado");
    }

    private Espiao<SaidaReserva> reservar(String unidade, AreaComum area, LocalDate dia) {
        Espiao<SaidaReserva> espiao = Espiao.de(SaidaReserva.class);
        cenario.reservarAreaComum().executar(new PedidoReserva(Cenario.morador(unidade),
                cenario.unidade(unidade).id(), area, dia), espiao.saida());
        return espiao;
    }
}
