package br.pucminas.despacha.nucleo.cotacao;

import br.pucminas.despacha.nucleo.dominio.OpcaoFrete;

import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/** RN14: final price, then delivery time, then carrier name (and service, so the order is always stable). */
public class OrdenadorOpcoes {

    static final Comparator<OpcaoFrete> ORDEM = Comparator.comparing(OpcaoFrete::precoFinal)
            .thenComparingInt(OpcaoFrete::prazoDiasUteis)
            .thenComparing(OpcaoFrete::transportadora)
            .thenComparing(OpcaoFrete::servico);

    public List<OpcaoFrete> ordenar(List<OpcaoFrete> opcoes) {
        List<OpcaoFrete> ordenadas = opcoes.stream().sorted(ORDEM).toList();
        return IntStream.range(0, ordenadas.size()).mapToObj(i -> ordenadas.get(i).naPosicao(i + 1)).toList();
    }
}
