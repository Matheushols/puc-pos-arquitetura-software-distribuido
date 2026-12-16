package br.pucminas.bloco.casosdeuso.cobranca;

import br.pucminas.bloco.casosdeuso.portas.Relogio;
import br.pucminas.bloco.casosdeuso.portas.RepositorioCobrancas;
import br.pucminas.bloco.casosdeuso.portas.RepositorioCondominios;
import br.pucminas.bloco.casosdeuso.portas.RepositorioUnidades;
import br.pucminas.bloco.entidades.Cobranca;
import br.pucminas.bloco.entidades.PoliticaEncargos;
import br.pucminas.bloco.entidades.Unidade;

import java.time.LocalDate;

/** The charges of one unit: its residents see their own, the síndico and the administrator see any. */
public final class ConsultarCobrancasDaUnidade {

    private final RepositorioUnidades unidades;
    private final RepositorioCondominios condominios;
    private final RepositorioCobrancas cobrancas;
    private final Relogio relogio;

    public ConsultarCobrancasDaUnidade(RepositorioUnidades unidades, RepositorioCondominios condominios,
                                       RepositorioCobrancas cobrancas, Relogio relogio) {
        this.unidades = unidades;
        this.condominios = condominios;
        this.cobrancas = cobrancas;
        this.relogio = relogio;
    }

    public void executar(PedidoCobrancasDaUnidade pedido, SaidaCobrancasDaUnidade saida) {
        Unidade unidade = unidades.porId(pedido.unidade()).orElse(null);
        if (unidade == null) {
            saida.naoEncontrado("unidade " + pedido.unidade());
            return;
        }
        if (!pedido.solicitante().podeAgirPela(unidade)) {
            saida.acessoNegado();
            return;
        }
        PoliticaEncargos politica = condominios.porId(unidade.condominio()).orElseThrow().politicaEncargos();
        LocalDate hoje = relogio.hoje();
        saida.apresentar(new RespostaCobrancasDaUnidade(unidade.id(), unidade.identificacao(),
                cobrancas.daUnidade(unidade.id()).stream().map(c -> linha(c, politica, hoje)).toList()));
    }

    private static LinhaCobrancaDaUnidade linha(Cobranca c, PoliticaEncargos politica, LocalDate hoje) {
        return new LinhaCobrancaDaUnidade(c.id(), c.competencia(), c.principal(),
                c.adicionais().stream().map(i -> new LinhaItem(i.descricao(), i.valor())).toList(),
                c.total(), c.vencimento(), c.statusEm(hoje),
                c.estaPaga() ? null : c.devidoEm(hoje, politica),
                c.nossoNumero(), c.linhaDigitavel(), c.pagoEm(), c.valorPago(),
                c.encargos().multa(), c.encargos().juros());
    }
}
