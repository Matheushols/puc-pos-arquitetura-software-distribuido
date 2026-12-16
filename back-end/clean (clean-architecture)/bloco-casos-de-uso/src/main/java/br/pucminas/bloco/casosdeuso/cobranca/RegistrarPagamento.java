package br.pucminas.bloco.casosdeuso.cobranca;

import br.pucminas.bloco.casosdeuso.comum.Transacao;
import br.pucminas.bloco.casosdeuso.portas.RepositorioCobrancas;
import br.pucminas.bloco.casosdeuso.portas.RepositorioCondominios;
import br.pucminas.bloco.casosdeuso.portas.RepositorioUnidades;
import br.pucminas.bloco.casosdeuso.portas.UnidadeDeTrabalho;
import br.pucminas.bloco.entidades.Cobranca;
import br.pucminas.bloco.entidades.CobrancaJaPaga;
import br.pucminas.bloco.entidades.Condominio;
import br.pucminas.bloco.entidades.PagamentoDivergente;
import br.pucminas.bloco.entidades.Unidade;

/** RF05: the charge computes its own penalty and interest (RN07) and records the payment. */
public final class RegistrarPagamento {

    private final RepositorioCobrancas cobrancas;
    private final RepositorioUnidades unidades;
    private final RepositorioCondominios condominios;
    private final UnidadeDeTrabalho transacao;

    public RegistrarPagamento(RepositorioCobrancas cobrancas, RepositorioUnidades unidades,
                              RepositorioCondominios condominios, UnidadeDeTrabalho transacao) {
        this.cobrancas = cobrancas;
        this.unidades = unidades;
        this.condominios = condominios;
        this.transacao = transacao;
    }

    public void executar(PedidoPagamento pedido, SaidaPagamento saida) {
        Transacao.executarEApresentar(transacao, () -> registrar(pedido, saida));
    }

    private Runnable registrar(PedidoPagamento pedido, SaidaPagamento saida) {
        Cobranca cobranca = cobrancas.porNossoNumeroParaAtualizar(pedido.nossoNumero()).orElse(null);
        if (cobranca == null) {
            return () -> saida.naoEncontrado("boleto " + pedido.nossoNumero());
        }
        Unidade unidade = unidades.porId(cobranca.unidade()).orElseThrow();
        Condominio condominio = condominios.porId(unidade.condominio()).orElseThrow();
        try {
            cobranca.registrarPagamento(pedido.pagoEm(), pedido.valor(), condominio.politicaEncargos());
        } catch (CobrancaJaPaga e) {
            return () -> saida.cobrancaJaPaga(cobranca.id());
        } catch (PagamentoDivergente e) {
            return () -> saida.pagamentoDivergente(e.devido());
        }
        cobrancas.salvar(cobranca);
        RespostaPagamento resposta = new RespostaPagamento(cobranca.id(), unidade.identificacao(),
                cobranca.competencia(), cobranca.total(), cobranca.pagoEm(), cobranca.encargos().diasDeAtraso(),
                cobranca.encargos().multa(), cobranca.encargos().juros(), cobranca.valorPago(), cobranca.status());
        return () -> saida.apresentar(resposta);
    }
}
