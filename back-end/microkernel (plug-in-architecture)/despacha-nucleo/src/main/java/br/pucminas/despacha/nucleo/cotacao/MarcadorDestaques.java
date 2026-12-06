package br.pucminas.despacha.nucleo.cotacao;

import br.pucminas.despacha.nucleo.dominio.Destaque;
import br.pucminas.despacha.nucleo.dominio.OpcaoFrete;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * RN15: tags the cheapest and the fastest option. Expects the list already ordered (RN14),
 * so on a tie the first one in that order wins. One option may get both tags.
 */
public class MarcadorDestaques {

    public List<OpcaoFrete> marcar(List<OpcaoFrete> ordenadas) {
        if (ordenadas.isEmpty()) {
            return ordenadas;
        }
        List<OpcaoFrete> marcadas = new ArrayList<>(ordenadas);
        marcar(marcadas, primeiraMenor(marcadas, Comparator.comparing(OpcaoFrete::precoFinal)), Destaque.MAIS_BARATA);
        marcar(marcadas, primeiraMenor(marcadas, Comparator.comparingInt(OpcaoFrete::prazoDiasUteis)), Destaque.MAIS_RAPIDA);
        return List.copyOf(marcadas);
    }

    private static int primeiraMenor(List<OpcaoFrete> opcoes, Comparator<OpcaoFrete> criterio) {
        int indice = 0;
        for (int i = 1; i < opcoes.size(); i++) {
            if (criterio.compare(opcoes.get(i), opcoes.get(indice)) < 0) {
                indice = i;
            }
        }
        return indice;
    }

    private static void marcar(List<OpcaoFrete> opcoes, int indice, Destaque destaque) {
        opcoes.set(indice, opcoes.get(indice).comDestaque(destaque));
    }
}
