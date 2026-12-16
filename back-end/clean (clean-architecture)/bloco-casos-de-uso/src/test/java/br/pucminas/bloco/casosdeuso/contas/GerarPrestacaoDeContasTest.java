package br.pucminas.bloco.casosdeuso.contas;

import br.pucminas.bloco.casosdeuso.cobranca.PedidoEmissao;
import br.pucminas.bloco.casosdeuso.cobranca.PedidoPagamento;
import br.pucminas.bloco.casosdeuso.cobranca.SaidaEmissao;
import br.pucminas.bloco.casosdeuso.cobranca.SaidaPagamento;
import br.pucminas.bloco.casosdeuso.fechamento.PedidoFechamento;
import br.pucminas.bloco.casosdeuso.memoria.Cenario;
import br.pucminas.bloco.casosdeuso.memoria.Espiao;
import br.pucminas.bloco.casosdeuso.memoria.SaidaFechamentoEspia;
import br.pucminas.bloco.entidades.Dinheiro;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static br.pucminas.bloco.casosdeuso.memoria.Cenario.DEZEMBRO;
import static br.pucminas.bloco.casosdeuso.memoria.Cenario.IPE;
import static br.pucminas.bloco.casosdeuso.memoria.Cenario.SINDICO;
import static org.assertj.core.api.Assertions.assertThat;

class GerarPrestacaoDeContasTest {

    private final Cenario cenario = new Cenario();

    @Test
    void competenciaAbertaNaoTemPrestacaoDeContas() {
        Espiao<SaidaPrestacaoDeContas> espiao = Espiao.de(SaidaPrestacaoDeContas.class);

        cenario.gerarPrestacaoDeContas().executar(new PedidoPrestacaoDeContas(SINDICO, IPE, DEZEMBRO), espiao.saida());

        assertThat(espiao.metodo()).isEqualTo("competenciaNaoFechada");
    }

    @Test
    void dezembroComOPagamentoAtrasadoDo504() {
        cenario.fecharMesERatear().executar(new PedidoFechamento(SINDICO, IPE, DEZEMBRO), new SaidaFechamentoEspia());
        cenario.emitirCobrancas().executar(new PedidoEmissao(SINDICO, IPE, DEZEMBRO),
                Espiao.de(SaidaEmissao.class).saida());
        String boleto504 = cenario.cobrancas.daUnidadeNaCompetencia(cenario.unidade("504").id(), DEZEMBRO)
                .nossoNumero();
        cenario.registrarPagamento().executar(new PedidoPagamento(boleto504, LocalDate.of(2027, 1, 20),
                Dinheiro.de("748.98")), Espiao.de(SaidaPagamento.class).saida());
        Espiao<SaidaPrestacaoDeContas> espiao = Espiao.de(SaidaPrestacaoDeContas.class);

        cenario.gerarPrestacaoDeContas().executar(new PedidoPrestacaoDeContas(Cenario.morador("302"), IPE, DEZEMBRO),
                espiao.saida());

        RespostaPrestacaoDeContas contas = espiao.resposta(RespostaPrestacaoDeContas.class);
        assertThat(contas.despesas()).hasSize(7);
        assertThat(contas.despesasOrdinarias()).isEqualTo(Dinheiro.de("18600.00"));
        assertThat(contas.creditoAoFundo()).isEqualTo(Dinheiro.de("1860.12"));
        assertThat(contas.totalDasCotas()).isEqualTo(Dinheiro.de("20460.12"));
        assertThat(contas.cobrancasEmitidas()).isEqualTo(24);
        assertThat(contas.cobrancasPagas()).isEqualTo(1);
        assertThat(contas.arrecadado()).isEqualTo(Dinheiro.de("748.98"));
        assertThat(contas.encargosRecebidos()).isEqualTo(Dinheiro.de("18.26"));
        assertThat(contas.emAberto()).isEqualTo(Dinheiro.de("19729.40"));
    }
}
