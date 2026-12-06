package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.pipeline.mensagens.LancamentoCategorizado;
import br.pucminas.lastro.pipeline.mensagens.LancamentoNormalizado;
import br.pucminas.lastro.pipeline.nucleo.Filtro;
import br.pucminas.lastro.pipeline.nucleo.Saida;

import java.util.Comparator;
import java.util.List;

/** Transformer: the first rule, by ascending priority, that matches decides the category (RN12, RN13). */
public final class Categorizador implements Filtro<LancamentoNormalizado, LancamentoCategorizado> {

    private final List<RegraDeCategoria> regras;
    private final String categoriaPadrao;

    public Categorizador(List<RegraDeCategoria> regras, String categoriaPadrao) {
        this.regras = regras.stream().sorted(Comparator.comparingInt(RegraDeCategoria::prioridade)).toList();
        this.categoriaPadrao = categoriaPadrao;
    }

    @Override
    public void processar(LancamentoNormalizado lancamento, Saida<LancamentoCategorizado> saida) {
        LancamentoCategorizado categorizado = regras.stream()
                .filter(regra -> casa(regra, lancamento))
                .findFirst()
                .map(regra -> new LancamentoCategorizado(lancamento, regra.categoria(), regra.prioridade(),
                        regra.registrarSemTitulo()))
                .orElseGet(() -> new LancamentoCategorizado(lancamento, categoriaPadrao, null, false));
        saida.emitir(categorizado);
    }

    private static boolean casa(RegraDeCategoria regra, LancamentoNormalizado lancamento) {
        return regra.sentido().aceita(lancamento.sentido())
                && lancamento.historicoNormalizado().contains(regra.texto());
    }
}
