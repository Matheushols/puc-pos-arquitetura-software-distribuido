package br.pucminas.bloco.casosdeuso.contas;

import br.pucminas.bloco.casosdeuso.portas.Relogio;
import br.pucminas.bloco.casosdeuso.portas.RepositorioCobrancas;
import br.pucminas.bloco.casosdeuso.portas.RepositorioCondominios;
import br.pucminas.bloco.casosdeuso.portas.RepositorioDespesas;
import br.pucminas.bloco.casosdeuso.portas.RepositorioRateios;
import br.pucminas.bloco.entidades.Cobranca;
import br.pucminas.bloco.entidades.Condominio;
import br.pucminas.bloco.entidades.Cota;
import br.pucminas.bloco.entidades.Dinheiro;
import br.pucminas.bloco.entidades.Rateio;

import java.util.Comparator;
import java.util.List;

/** RF09: the accounts of a closed month, from the stored apportionment; nothing is recalculated. */
public final class GerarPrestacaoDeContas {

    private final RepositorioCondominios condominios;
    private final RepositorioDespesas despesas;
    private final RepositorioRateios rateios;
    private final RepositorioCobrancas cobrancas;
    private final Relogio relogio;

    public GerarPrestacaoDeContas(RepositorioCondominios condominios, RepositorioDespesas despesas,
                                  RepositorioRateios rateios, RepositorioCobrancas cobrancas, Relogio relogio) {
        this.condominios = condominios;
        this.despesas = despesas;
        this.rateios = rateios;
        this.cobrancas = cobrancas;
        this.relogio = relogio;
    }

    public void executar(PedidoPrestacaoDeContas pedido, SaidaPrestacaoDeContas saida) {
        if (!pedido.solicitante().participaDe(pedido.condominio())) {
            saida.acessoNegado();
            return;
        }
        Condominio condominio = condominios.porId(pedido.condominio()).orElse(null);
        if (condominio == null) {
            saida.naoEncontrado("condomínio " + pedido.condominio());
            return;
        }
        Rateio rateio = rateios.buscar(condominio.id(), pedido.competencia()).orElse(null);
        if (rateio == null) {
            saida.competenciaNaoFechada(pedido.competencia());
            return;
        }
        List<LinhaDespesa> linhas = despesas.daCompetencia(condominio.id(), pedido.competencia()).stream()
                .map(d -> new LinhaDespesa(d.categoria(), d.descricao(), d.valor()))
                .sorted(Comparator.comparing(LinhaDespesa::categoria))
                .toList();
        List<Cobranca> doMes = cobrancas.daCompetencia(condominio.id(), pedido.competencia());
        List<Cobranca> pagas = doMes.stream().filter(Cobranca::estaPaga).toList();

        saida.apresentar(new RespostaPrestacaoDeContas(condominio.nome(), pedido.competencia(), relogio.hoje(),
                linhas, rateio.despesasOrdinarias(), condominio.politicaFundo().percentual(), rateio.fundoReserva(),
                rateio.sobraParaFundo(), rateio.total(), Dinheiro.somar(rateio.cotas().stream().map(Cota::valor)),
                doMes.size(), pagas.size(),
                Dinheiro.somar(pagas.stream().map(Cobranca::valorPago)),
                Dinheiro.somar(pagas.stream().map(c -> c.encargos().total())),
                Dinheiro.somar(doMes.stream().filter(c -> !c.estaPaga()).map(Cobranca::total))));
    }
}
