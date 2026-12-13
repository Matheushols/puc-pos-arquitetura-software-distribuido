package br.pucminas.plantao.ui.views;

import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.AccessDeniedException;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.ErrorParameter;
import com.vaadin.flow.router.HasErrorParameter;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import jakarta.servlet.http.HttpServletResponse;

/** Section 18: a profile that opens a screen it may not use (the reception on /triagem, T19). */
@AnonymousAllowed
public class AcessoNegadoView extends VerticalLayout implements HasErrorParameter<AccessDeniedException> {

    public AcessoNegadoView() {
        add(new H2("Acesso negado"),
                new Paragraph("O seu perfil não pode abrir esta tela."),
                new Anchor("", "Voltar para a minha tela"));
    }

    @Override
    public int setErrorParameter(BeforeEnterEvent evento, ErrorParameter<AccessDeniedException> parametro) {
        return HttpServletResponse.SC_FORBIDDEN;
    }
}
