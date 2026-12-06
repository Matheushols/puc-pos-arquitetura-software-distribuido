package br.pucminas.lastro.pipeline.filtros;

import br.pucminas.lastro.pipeline.mensagens.Rejeicao;
import br.pucminas.lastro.pipeline.nucleo.Consumidor;
import br.pucminas.lastro.pipeline.nucleo.Desviado;

import java.util.ArrayList;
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

    public List<Rejeicao> rejeicoes() {
        return List.copyOf(rejeicoes);
    }
}
