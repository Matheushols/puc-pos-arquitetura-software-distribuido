package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.pipeline.mensagens.Rejeicao;
import br.pucminas.lastro.pipeline.nucleo.Consumidor;
import br.pucminas.lastro.pipeline.nucleo.Desviado;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Consumer of the side channel: collects the rejected lines with their reasons (RN08). */
public final class GravadorQuarentena implements Consumidor<Desviado> {

    private final List<Rejeicao> rejeicoes = new ArrayList<>();

    @Override
    public void consumir(Desviado item) {
        if (!(item instanceof Rejeicao rejeicao)) {
            throw new IllegalArgumentException("A quarentena só recebe rejeições: " + item.getClass().getSimpleName());
        }
        rejeicoes.add(rejeicao);
    }

    /**
     * In file order: rejections come from filters running on different threads, so their arrival order is a race;
     * the report lists them by line, the way the person reading the statement checks them.
     */
    public List<Rejeicao> rejeicoes() {
        return rejeicoes.stream().sorted(Comparator.comparingInt(Rejeicao::linha)).toList();
    }
}
