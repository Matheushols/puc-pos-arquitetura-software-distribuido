package br.pucminas.bloco.casosdeuso.despesas;

import br.pucminas.bloco.casosdeuso.comum.Transacao;
import br.pucminas.bloco.casosdeuso.portas.RepositorioCondominios;
import br.pucminas.bloco.casosdeuso.portas.RepositorioDespesas;
import br.pucminas.bloco.casosdeuso.portas.RepositorioRateios;
import br.pucminas.bloco.casosdeuso.portas.UnidadeDeTrabalho;
import br.pucminas.bloco.entidades.Despesa;
import br.pucminas.bloco.entidades.DespesaId;

/** RF02: an ordinary expense of a month that is still open. */
public final class LancarDespesa {

    private final RepositorioCondominios condominios;
    private final RepositorioDespesas despesas;
    private final RepositorioRateios rateios;
    private final UnidadeDeTrabalho transacao;

    public LancarDespesa(RepositorioCondominios condominios, RepositorioDespesas despesas,
                         RepositorioRateios rateios, UnidadeDeTrabalho transacao) {
        this.condominios = condominios;
        this.despesas = despesas;
        this.rateios = rateios;
        this.transacao = transacao;
    }

    public void executar(PedidoDespesa pedido, SaidaDespesa saida) {
        if (!pedido.solicitante().gere(pedido.condominio())) {
            saida.acessoNegado();
            return;
        }
        Transacao.executarEApresentar(transacao, () -> lancar(pedido, saida));
    }

    private Runnable lancar(PedidoDespesa pedido, SaidaDespesa saida) {
        if (!condominios.bloquear(pedido.condominio())) {
            return () -> saida.naoEncontrado("condomínio " + pedido.condominio());
        }
        if (rateios.existe(pedido.condominio(), pedido.competencia())) {
            return () -> saida.competenciaFechada(pedido.competencia());                          // RN05
        }
        Despesa despesa = new Despesa(DespesaId.novo(), pedido.condominio(), pedido.competencia(),
                pedido.categoria(), pedido.descricao(), pedido.valor());
        despesas.salvar(despesa);
        RespostaDespesa resposta = new RespostaDespesa(despesa.id(), despesa.competencia(), despesa.categoria(),
                despesa.descricao(), despesa.valor());
        return () -> saida.apresentar(resposta);
    }
}
