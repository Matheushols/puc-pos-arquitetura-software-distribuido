package br.pucminas.hospeda.negocio;

import br.pucminas.hospeda.dominio.Estadia;
import br.pucminas.hospeda.dominio.MinimoDeNoitesNaoAtingido;
import br.pucminas.hospeda.dominio.RegraMinimoNoites;

import java.util.Comparator;
import java.util.List;

/** RN04: the strictest rule touched by the stay is the one that applies. */
public final class PoliticaMinimoNoites {

    public void verificar(Estadia estadia, List<RegraMinimoNoites> regras) {
        regras.stream()
                .filter(regra -> regra.violadaPor(estadia))
                .max(Comparator.comparingInt(RegraMinimoNoites::minimo))
                .ifPresent(regra -> {
                    throw new MinimoDeNoitesNaoAtingido(regra, estadia);
                });
    }
}
