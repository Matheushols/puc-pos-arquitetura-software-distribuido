package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.pipeline.mensagens.LancamentoNormalizado;
import br.pucminas.lastro.pipeline.nucleo.Filtro;
import br.pucminas.lastro.pipeline.nucleo.Saida;

import java.util.Set;

/** Deliberately wrong: a filter that reaches into another filter instead of using the pipe (T26). */
public class ValidadorQueChamaODeduplicador implements Filtro<LancamentoNormalizado, LancamentoNormalizado> {

    private final Deduplicador atalho = new Deduplicador(1, Set.of());

    @Override
    public void processar(LancamentoNormalizado entrada, Saida<LancamentoNormalizado> saida) {
        atalho.processar(entrada, saida);
    }
}
