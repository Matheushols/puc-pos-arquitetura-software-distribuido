package br.pucminas.plantao.arquitetura.violacoes.apresentacao;

import com.vaadin.flow.component.UI;

/** T21: a ViewModel that touches Vaadin. It exists only to show the rule failing. */
public class ViewModelComVaadin {

    public void atualizar() {
        UI.getCurrent().access(() -> { });
    }
}
