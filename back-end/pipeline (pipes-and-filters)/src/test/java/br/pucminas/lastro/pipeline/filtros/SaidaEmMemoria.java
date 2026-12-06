package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.pipeline.nucleo.Desviado;
import br.pucminas.lastro.pipeline.nucleo.Saida;

import java.util.ArrayList;
import java.util.List;

/** Collects what a filter does, so it can be tested with a list in and a list out, without threads. */
final class SaidaEmMemoria<S> implements Saida<S> {

    final List<S> emitidos = new ArrayList<>();
    final List<Desviado> desviados = new ArrayList<>();
    int descartados;

    @Override
    public void emitir(S item) {
        emitidos.add(item);
    }

    @Override
    public void descartar() {
        descartados++;
    }

    @Override
    public void desviar(Desviado item) {
        desviados.add(item);
    }
}
