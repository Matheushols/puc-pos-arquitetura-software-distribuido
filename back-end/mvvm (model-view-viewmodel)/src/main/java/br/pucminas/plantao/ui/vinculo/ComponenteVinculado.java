package br.pucminas.plantao.ui.vinculo;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.html.Div;

/** A piece of screen with its own bindings, alive while it is attached (a room card, for example). */
public abstract class ComponenteVinculado extends Div {

    protected final Vinculos vinculos = new Vinculos();

    @Override
    protected void onAttach(AttachEvent evento) {
        vinculos.ativar(evento.getUI());
    }

    @Override
    protected void onDetach(DetachEvent evento) {
        vinculos.desativar();
    }
}
