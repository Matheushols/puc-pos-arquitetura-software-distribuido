package br.pucminas.bloco.casosdeuso.cobranca;

import br.pucminas.bloco.casosdeuso.fechamento.PedidoFechamento;
import br.pucminas.bloco.casosdeuso.memoria.Cenario;
import br.pucminas.bloco.casosdeuso.memoria.Espiao;
import br.pucminas.bloco.casosdeuso.memoria.SaidaFechamentoEspia;

import static br.pucminas.bloco.casosdeuso.memoria.Cenario.DEZEMBRO;
import static br.pucminas.bloco.casosdeuso.memoria.Cenario.IPE;
import static br.pucminas.bloco.casosdeuso.memoria.Cenario.SINDICO;

/** December closed and charged on 01/01/2027, as in section 15.3 and 15.4. */
final class CobrancaDoExemplo {

    private CobrancaDoExemplo() {
    }

    static Cenario dezembroCobrado() {
        Cenario cenario = new Cenario();
        cenario.fecharMesERatear().executar(new PedidoFechamento(SINDICO, IPE, DEZEMBRO), new SaidaFechamentoEspia());
        cenario.emitirCobrancas().executar(new PedidoEmissao(SINDICO, IPE, DEZEMBRO),
                Espiao.de(SaidaEmissao.class).saida());
        cenario.notificador.limpar();
        return cenario;
    }
}
