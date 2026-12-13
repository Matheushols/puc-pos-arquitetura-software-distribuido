package br.pucminas.plantao.ui.componentes;

import br.pucminas.plantao.apresentacao.fila.PainelFilaViewModel;
import br.pucminas.plantao.ui.vinculo.ComponenteVinculado;

/** The room cards of the panel, one per room the ViewModel lists. */
public final class Consultorios extends ComponenteVinculado {

    private Consultorios(PainelFilaViewModel vm) {
        addClassName("consultorios");
        vinculos.lista(vm.consultorios(), cartoes -> {
            removeAll();
            cartoes.forEach(cartao -> add(new CartaoConsultorio(cartao)));
        });
    }

    public static Consultorios de(PainelFilaViewModel vm) {
        return new Consultorios(vm);
    }
}
