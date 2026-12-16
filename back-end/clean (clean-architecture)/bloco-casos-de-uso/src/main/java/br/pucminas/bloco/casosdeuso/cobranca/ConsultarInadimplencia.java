package br.pucminas.bloco.casosdeuso.cobranca;

import br.pucminas.bloco.casosdeuso.portas.Relogio;
import br.pucminas.bloco.casosdeuso.portas.RepositorioCobrancas;
import br.pucminas.bloco.casosdeuso.portas.RepositorioCondominios;
import br.pucminas.bloco.casosdeuso.portas.RepositorioUnidades;
import br.pucminas.bloco.entidades.Cobranca;
import br.pucminas.bloco.entidades.Competencia;
import br.pucminas.bloco.entidades.Condominio;
import br.pucminas.bloco.entidades.Dinheiro;
import br.pucminas.bloco.entidades.Unidade;
import br.pucminas.bloco.entidades.UnidadeId;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * RF06: units with any charge past due and unpaid (RN08). Only the síndico and the administrator see the list
 * (section 17), and it does not restrict the use of common areas (RN09).
 */
public final class ConsultarInadimplencia {

    /** "504" before "1101": shorter identifications first, then alphabetical. */
    static final Comparator<String> ORDEM_DAS_UNIDADES =
            Comparator.comparingInt(String::length).thenComparing(Comparator.naturalOrder());

    private final RepositorioCondominios condominios;
    private final RepositorioUnidades unidades;
    private final RepositorioCobrancas cobrancas;
    private final Relogio relogio;

    public ConsultarInadimplencia(RepositorioCondominios condominios, RepositorioUnidades unidades,
                                  RepositorioCobrancas cobrancas, Relogio relogio) {
        this.condominios = condominios;
        this.unidades = unidades;
        this.cobrancas = cobrancas;
        this.relogio = relogio;
    }

    public void executar(PedidoInadimplencia pedido, SaidaInadimplencia saida) {
        if (!pedido.solicitante().gere(pedido.condominio())) {
            saida.acessoNegado();
            return;
        }
        Condominio condominio = condominios.porId(pedido.condominio()).orElse(null);
        if (condominio == null) {
            saida.naoEncontrado("condomínio " + pedido.condominio());
            return;
        }
        LocalDate hoje = relogio.hoje();
        Map<UnidadeId, Unidade> porId = unidades.doCondominio(condominio.id()).stream()
                .collect(Collectors.toMap(Unidade::id, Function.identity()));
        Map<UnidadeId, List<Cobranca>> vencidas = cobrancas.emAberto(condominio.id()).stream()
                .filter(c -> c.vencidaEm(hoje))
                .collect(Collectors.groupingBy(Cobranca::unidade));

        List<LinhaInadimplente> linhas = vencidas.entrySet().stream()
                .map(e -> linha(porId.get(e.getKey()), e.getValue(), condominio, hoje))
                .sorted(Comparator.comparing(LinhaInadimplente::unidade, ORDEM_DAS_UNIDADES))
                .toList();
        saida.apresentar(new RespostaInadimplencia(condominio.nome(), hoje, linhas,
                Dinheiro.somar(linhas.stream().map(LinhaInadimplente::totalDevido))));
    }

    private static LinhaInadimplente linha(Unidade unidade, List<Cobranca> vencidas, Condominio condominio,
                                           LocalDate hoje) {
        Dinheiro original = Dinheiro.somar(vencidas.stream().map(Cobranca::total));
        Dinheiro encargos = Dinheiro.somar(vencidas.stream()
                .map(c -> c.encargosEm(hoje, condominio.politicaEncargos()).total()));
        Competencia maisAntiga = vencidas.stream().map(Cobranca::competencia).min(Comparator.naturalOrder())
                .orElseThrow();
        return new LinhaInadimplente(unidade.identificacao(), vencidas.size(), maisAntiga, original, encargos,
                original.mais(encargos));
    }
}
