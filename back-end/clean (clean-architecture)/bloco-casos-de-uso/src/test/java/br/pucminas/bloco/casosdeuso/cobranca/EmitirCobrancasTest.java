package br.pucminas.bloco.casosdeuso.cobranca;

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

class EmitirCobrancasTest {

    private final Cenario cenario = new Cenario();
    private final Espiao<SaidaEmissao> espiao = Espiao.de(SaidaEmissao.class);

    @Test
    void vinteEQuatroBoletosVencendoNaTercaFeira5DeJaneiro() {
        cenario.fecharMesERatear().executar(new PedidoFechamento(SINDICO, IPE, DEZEMBRO), new SaidaFechamentoEspia());

        cenario.emitirCobrancas().executar(new PedidoEmissao(SINDICO, IPE, DEZEMBRO), espiao.saida());

        RespostaEmissao resposta = espiao.resposta(RespostaEmissao.class);
        assertThat(resposta.vencimento()).isEqualTo(LocalDate.of(2027, 1, 5));
        assertThat(resposta.cobrancas()).hasSize(24).allSatisfy(c -> assertThat(c.nossoNumero()).isNotNull());
        assertThat(resposta.total()).isEqualTo(Dinheiro.de("20460.12"));
        assertThat(cenario.notificador.avisos()).hasSize(24);
        assertThat(cenario.cobrancas.daCompetencia(IPE, DEZEMBRO)).hasSize(24);
    }

    @Test
    void competenciaAbertaNaoEhCobrada() {
        cenario.emitirCobrancas().executar(new PedidoEmissao(SINDICO, IPE, DEZEMBRO), espiao.saida());

        assertThat(espiao.metodo()).isEqualTo("competenciaNaoFechada");
    }

    @Test
    void cobrancasSaoEmitidasUmaVez() {
        Cenario cobrado = CobrancaDoExemplo.dezembroCobrado();

        cobrado.emitirCobrancas().executar(new PedidoEmissao(SINDICO, IPE, DEZEMBRO), espiao.saida());

        assertThat(espiao.metodo()).isEqualTo("cobrancasJaEmitidas");
        assertThat(cobrado.cobrancas.daCompetencia(IPE, DEZEMBRO)).hasSize(24);
        assertThat(cobrado.notificador.avisos()).isEmpty();
    }
}
