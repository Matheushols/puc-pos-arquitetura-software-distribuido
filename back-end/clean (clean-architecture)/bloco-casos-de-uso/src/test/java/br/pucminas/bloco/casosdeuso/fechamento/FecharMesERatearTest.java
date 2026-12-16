package br.pucminas.bloco.casosdeuso.fechamento;

import br.pucminas.bloco.casosdeuso.comum.Papel;
import br.pucminas.bloco.casosdeuso.comum.Solicitante;
import br.pucminas.bloco.casosdeuso.memoria.Cenario;
import br.pucminas.bloco.casosdeuso.memoria.RepositorioDespesasEmMemoria;
import br.pucminas.bloco.casosdeuso.memoria.RepositorioRateiosEmMemoria;
import br.pucminas.bloco.casosdeuso.memoria.SaidaFechamentoEspia;
import br.pucminas.bloco.casosdeuso.memoria.RelogioFalso;
import br.pucminas.bloco.casosdeuso.memoria.RepositorioCondominiosEmMemoria;
import br.pucminas.bloco.casosdeuso.memoria.RepositorioUnidadesEmMemoria;
import br.pucminas.bloco.casosdeuso.portas.UnidadeDeTrabalho;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.Condominio;
import br.pucminas.bloco.entidades.CondominioId;
import br.pucminas.bloco.entidades.Dinheiro;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static br.pucminas.bloco.casosdeuso.memoria.Cenario.DEZEMBRO;
import static br.pucminas.bloco.casosdeuso.memoria.Cenario.IPE;
import static br.pucminas.bloco.casosdeuso.memoria.Cenario.SINDICO;
import static org.assertj.core.api.Assertions.assertThat;

class FecharMesERatearTest {

    /** Section 18.3, as written there: no Spring, no database, no HTTP. */
    @Test
    void fechamentoDeDezembroRateiaPelaFracaoIdealEMandaASobraParaOFundo() {
        var condominios = new RepositorioCondominiosEmMemoria();
        condominios.salvar(Condominio.comRegrasPadrao(IPE, "Edifício Ipê Amarelo", "Belo Horizonte"));
        var unidades = new RepositorioUnidadesEmMemoria(Cenario.unidadesDoIpe());
        var despesas = new RepositorioDespesasEmMemoria(Cenario.despesasDeDezembro());          // 18.600,00
        var rateios = new RepositorioRateiosEmMemoria();
        var espiao = new SaidaFechamentoEspia();
        var caso = new FecharMesERatear(condominios, unidades, despesas, rateios,
                new RelogioFalso("2027-01-01T06:00"), UnidadeDeTrabalho.direta());

        caso.executar(new PedidoFechamento(SINDICO, IPE, Competencia.de("2026-12")), espiao);

        assertThat(espiao.resposta().totalRateado()).isEqualTo(Dinheiro.de("20460.00"));
        assertThat(espiao.resposta().cotaDe("101")).isEqualTo(Dinheiro.de("730.72"));
        assertThat(espiao.resposta().cotaDe("1201")).isEqualTo(Dinheiro.de("1461.43"));
        assertThat(espiao.resposta().sobraParaFundo()).isEqualTo(Dinheiro.de("0.12"));
        assertThat(espiao.resposta().fundoReserva()).isEqualTo(Dinheiro.de("1860.00"));
        assertThat(espiao.resposta().percentualFundo()).isEqualByComparingTo(BigDecimal.TEN);
        assertThat(espiao.resposta().cotas()).hasSize(24);
    }

    @Test
    void t05FecharDuasVezes() {
        Cenario cenario = new Cenario();
        cenario.fecharMesERatear().executar(new PedidoFechamento(SINDICO, IPE, DEZEMBRO), new SaidaFechamentoEspia());
        var segunda = new SaidaFechamentoEspia();

        cenario.fecharMesERatear().executar(new PedidoFechamento(SINDICO, IPE, DEZEMBRO), segunda);

        assertThat(segunda.falha()).isEqualTo("competenciaJaFechada 2026-12");
    }

    @Test
    void competenciaQueAindaNaoComecouNaoFecha() {
        var espiao = new SaidaFechamentoEspia();

        new Cenario().fecharMesERatear().executar(
                new PedidoFechamento(SINDICO, IPE, Competencia.de("2027-02")), espiao);

        assertThat(espiao.falha()).isEqualTo("competenciaAindaNaoComecou 2027-02");
    }

    @Test
    void condominoNaoFechaOMes() {
        var espiao = new SaidaFechamentoEspia();

        new Cenario().fecharMesERatear().executar(new PedidoFechamento(Cenario.morador("302"), IPE, DEZEMBRO),
                espiao);

        assertThat(espiao.falha()).isEqualTo("acessoNegado");
    }

    @Test
    void sindicoDeOutroCondominioNaoFechaOMes() {
        var outro = new Solicitante("x", Papel.SINDICO, new CondominioId("jatoba"), null);
        var espiao = new SaidaFechamentoEspia();

        new Cenario().fecharMesERatear().executar(new PedidoFechamento(outro, IPE, DEZEMBRO), espiao);

        assertThat(espiao.falha()).isEqualTo("acessoNegado");
    }
}
