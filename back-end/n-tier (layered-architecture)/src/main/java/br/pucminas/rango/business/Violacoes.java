package br.pucminas.rango.business;

import br.pucminas.rango.business.excecao.RegraNegocioException;

import java.util.ArrayList;
import java.util.List;

/** Collects rule violations instead of stopping at the first, so a quote can list all of them. */
final class Violacoes {

    private final List<RegraNegocioException> encontradas = new ArrayList<>();

    boolean verificar(Runnable regra) {
        try {
            regra.run();
            return true;
        } catch (RegraNegocioException violacao) {
            encontradas.add(violacao);
            return false;
        }
    }

    void registrar(RegraNegocioException violacao) {
        encontradas.add(violacao);
    }

    List<RegraNegocioException> todas() {
        return List.copyOf(encontradas);
    }
}
