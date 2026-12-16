package br.pucminas.bloco.casosdeuso.fechamento;

import br.pucminas.bloco.casosdeuso.comum.Transacao;
import br.pucminas.bloco.casosdeuso.portas.Relogio;
import br.pucminas.bloco.casosdeuso.portas.RepositorioCondominios;
import br.pucminas.bloco.casosdeuso.portas.RepositorioDespesas;
import br.pucminas.bloco.casosdeuso.portas.RepositorioRateios;
import br.pucminas.bloco.casosdeuso.portas.RepositorioUnidades;
import br.pucminas.bloco.casosdeuso.portas.UnidadeDeTrabalho;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.Condominio;
import br.pucminas.bloco.entidades.FracoesInvalidas;
import br.pucminas.bloco.entidades.Rateio;
import br.pucminas.bloco.entidades.Unidade;
import br.pucminas.bloco.entidades.UnidadeId;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * RF03: closes a month and apportions it. The same object serves the API, the command line and the scheduler:
 * it does not know who called it nor how the result will be shown (section 9).
 */
public final class FecharMesERatear {

    private final RepositorioCondominios condominios;
    private final RepositorioUnidades unidades;
    private final RepositorioDespesas despesas;
    private final RepositorioRateios rateios;
    private final Relogio relogio;
    private final UnidadeDeTrabalho transacao;

    public FecharMesERatear(RepositorioCondominios condominios, RepositorioUnidades unidades,
                            RepositorioDespesas despesas, RepositorioRateios rateios, Relogio relogio,
                            UnidadeDeTrabalho transacao) {
        this.condominios = condominios;
        this.unidades = unidades;
        this.despesas = despesas;
        this.rateios = rateios;
        this.relogio = relogio;
        this.transacao = transacao;
    }

    public void executar(PedidoFechamento pedido, SaidaFechamento saida) {
        if (!pedido.solicitante().gere(pedido.condominio())) {
            saida.acessoNegado();
            return;
        }
        if (pedido.competencia().compareTo(Competencia.de(relogio.hoje())) > 0) {
            saida.competenciaAindaNaoComecou(pedido.competencia());
            return;
        }
        Transacao.executarEApresentar(transacao, () -> fechar(pedido, saida));
    }

    private Runnable fechar(PedidoFechamento pedido, SaidaFechamento saida) {
        if (!condominios.bloquear(pedido.condominio())) {
            return () -> saida.naoEncontrado("condomínio " + pedido.condominio());
        }
        if (rateios.existe(pedido.condominio(), pedido.competencia())) {
            return () -> saida.competenciaJaFechada(pedido.competencia());                         // RN05
        }
        Condominio condominio = condominios.porId(pedido.condominio()).orElseThrow();
        List<Unidade> doCondominio = unidades.doCondominio(pedido.condominio());
        Rateio rateio;
        try {
            rateio = Rateio.calcular(pedido.competencia(),
                    despesas.daCompetencia(pedido.condominio(), pedido.competencia()),
                    doCondominio,
                    condominio.politicaFundo());
        } catch (FracoesInvalidas e) {
            return () -> saida.fracoesInvalidas(e.soma());                                         // RN01
        }
        rateios.salvar(pedido.condominio(), rateio, relogio.agora());
        RespostaFechamento resposta = resposta(condominio, rateio, doCondominio);
        return () -> saida.apresentar(resposta);
    }

    /** Entities stay on this side of the boundary: the response carries only identifiers and values. */
    private static RespostaFechamento resposta(Condominio condominio, Rateio rateio, List<Unidade> unidades) {
        Map<UnidadeId, Unidade> porId = unidades.stream()
                .collect(Collectors.toMap(Unidade::id, Function.identity()));
        List<LinhaCota> cotas = rateio.cotas().stream().map(cota -> {
            Unidade unidade = porId.get(cota.unidade());
            return new LinhaCota(unidade.identificacao(), unidade.fracao(), cota.valor());
        }).toList();
        return new RespostaFechamento(condominio.id(), condominio.nome(), rateio.competencia(),
                rateio.despesasOrdinarias(), condominio.politicaFundo().percentual(), rateio.fundoReserva(),
                rateio.total(), rateio.sobraParaFundo(), cotas);
    }
}
