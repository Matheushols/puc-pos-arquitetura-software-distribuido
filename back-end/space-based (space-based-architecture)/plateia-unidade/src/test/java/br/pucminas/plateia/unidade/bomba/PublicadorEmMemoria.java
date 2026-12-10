package br.pucminas.plateia.unidade.bomba;

import br.pucminas.plateia.modelo.Mudanca;
import br.pucminas.plateia.unidade.erro.Erros;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A pump that only remembers, for tests that look at what a unit would have sent. */
public class PublicadorEmMemoria implements PublicadorMudancas {

    private final List<Mudanca> assincronas = Collections.synchronizedList(new ArrayList<>());
    private final List<Mudanca> sincronas = Collections.synchronizedList(new ArrayList<>());
    private volatile boolean disponivel = true;

    @Override
    public void publicar(List<Mudanca> mudancas) {
        assincronas.addAll(mudancas);
    }

    @Override
    public void publicarAgora(List<Mudanca> mudancas) {
        if (!disponivel) {
            throw Erros.bombaIndisponivel();
        }
        sincronas.addAll(mudancas);
    }

    @Override
    public boolean aceitaNovas() {
        return disponivel;
    }

    public void simularKafkaFora(boolean fora) {
        this.disponivel = !fora;
    }

    public List<Mudanca> assincronas() {
        return List.copyOf(assincronas);
    }

    public List<Mudanca> sincronas() {
        return List.copyOf(sincronas);
    }
}
