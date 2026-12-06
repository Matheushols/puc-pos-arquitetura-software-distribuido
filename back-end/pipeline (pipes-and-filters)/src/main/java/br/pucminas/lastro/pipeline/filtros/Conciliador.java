package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.dominio.OrigemConciliacao;
import br.pucminas.lastro.dominio.Sentido;
import br.pucminas.lastro.dominio.StatusLancamento;
import br.pucminas.lastro.pipeline.mensagens.Candidato;
import br.pucminas.lastro.pipeline.mensagens.LancamentoCategorizado;
import br.pucminas.lastro.pipeline.mensagens.LancamentoConciliado;
import br.pucminas.lastro.pipeline.mensagens.LancamentoNormalizado;
import br.pucminas.lastro.pipeline.nucleo.Filtro;
import br.pucminas.lastro.pipeline.nucleo.Saida;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Transformer that matches each entry against the snapshot of open bills (RN15 to RN19). Bills
 * reconciled automatically are reserved for the rest of the import; since the pipes keep the file
 * order, the outcome is deterministic.
 */
public final class Conciliador implements Filtro<LancamentoCategorizado, LancamentoConciliado> {

    static final int MAXIMO_SUGESTOES = 3;

    private final Map<BigDecimal, List<TituloEmAberto>> titulosPorValor;
    private final ParametrosConciliacao parametros;
    private final Set<Long> reservados = new HashSet<>();

    public Conciliador(List<TituloEmAberto> titulosEmAberto, ParametrosConciliacao parametros) {
        this.titulosPorValor = titulosEmAberto.stream()
                .collect(Collectors.groupingBy(titulo -> chaveDeValor(titulo.valor())));
        this.parametros = parametros;
    }

    @Override
    public void processar(LancamentoCategorizado categorizado, Saida<LancamentoConciliado> saida) {
        saida.emitir(decidir(categorizado, candidatos(categorizado.lancamento())));
    }

    private LancamentoConciliado decidir(LancamentoCategorizado categorizado, List<Pontuado> candidatos) {
        List<Candidato> sugestoes = candidatos.stream().limit(MAXIMO_SUGESTOES).map(Pontuado::candidato).toList();
        List<Pontuado> automaticos = candidatos.stream()
                .filter(pontuado -> pontuado.pontuacao() >= parametros.pontuacaoMinimaAutomatica())
                .toList();

        if (automaticos.size() == 1) {
            Pontuado escolhido = automaticos.getFirst();
            reservados.add(escolhido.titulo().id());
            return new LancamentoConciliado(categorizado, StatusLancamento.CONCILIADO, OrigemConciliacao.AUTOMATICA,
                    escolhido.candidato(), sugestoes, escolhido.titulo().categoria());
        }
        if (!candidatos.isEmpty()) {
            return resultado(categorizado, StatusLancamento.SUGESTAO, null, sugestoes);
        }
        if (categorizado.registrarSemTitulo()) {
            return resultado(categorizado, StatusLancamento.REGISTRADO_SEM_TITULO, OrigemConciliacao.REGRA, List.of());
        }
        return resultado(categorizado, StatusLancamento.PENDENTE, null, List.of());
    }

    private static LancamentoConciliado resultado(LancamentoCategorizado categorizado, StatusLancamento status,
                                                  OrigemConciliacao origem, List<Candidato> sugestoes) {
        return new LancamentoConciliado(categorizado, status, origem, null, sugestoes, categorizado.categoria());
    }

    /** RN15: same direction, exact amount, within the window, not reserved; best score first. */
    private List<Pontuado> candidatos(LancamentoNormalizado lancamento) {
        Sentido sentido = lancamento.sentido();
        return titulosPorValor.getOrDefault(chaveDeValor(lancamento.valor().abs()), List.of()).stream()
                .filter(titulo -> !reservados.contains(titulo.id()))
                .filter(titulo -> sentido.combinaCom(titulo.tipo()))
                .filter(titulo -> diasEntre(lancamento, titulo) <= parametros.janelaDias())
                .map(titulo -> new Pontuado(titulo, pontuar(lancamento, titulo), diasEntre(lancamento, titulo)))
                .sorted(Comparator.comparingInt(Pontuado::pontuacao).reversed()
                        .thenComparingLong(Pontuado::dias)
                        .thenComparingLong(pontuado -> pontuado.titulo().id()))
                .toList();
    }

    /** RN16: 50 for being a candidate, 30 if the history names the contact, up to 20 for the date. */
    private int pontuar(LancamentoNormalizado lancamento, TituloEmAberto titulo) {
        boolean citaOContato = titulo.nomesNoExtrato().stream()
                .anyMatch(nome -> !nome.isBlank() && lancamento.historicoNormalizado().contains(nome));
        long dias = diasEntre(lancamento, titulo);
        long pontosData = Math.max(0, parametros.pontosDataMaximo() - parametros.perdaPorDia() * dias);
        return parametros.pontosCandidato() + (citaOContato ? parametros.pontosNome() : 0) + (int) pontosData;
    }

    private static long diasEntre(LancamentoNormalizado lancamento, TituloEmAberto titulo) {
        return Math.abs(ChronoUnit.DAYS.between(titulo.vencimento(), lancamento.data()));
    }

    private static BigDecimal chaveDeValor(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.UNNECESSARY);
    }

    private record Pontuado(TituloEmAberto titulo, int pontuacao, long dias) {

        Candidato candidato() {
            return new Candidato(titulo.id(), titulo.versao(), pontuacao);
        }
    }
}
