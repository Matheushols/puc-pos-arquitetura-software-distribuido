package br.pucminas.plantao.ui.views;

import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.login.LoginForm;
import com.vaadin.flow.component.login.LoginI18n;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

/** Section 15: the only screen open to everyone. Spring Security checks the form posted to /login. */
@StyleSheet("context://css/plantao.css")
@Route("login")
@PageTitle("Entrar · Plantão")
@AnonymousAllowed
public class LoginView extends VerticalLayout implements BeforeEnterObserver {

    private final LoginForm formulario = new LoginForm();

    public LoginView() {
        addClassName("tela-login");
        setSizeFull();
        setAlignItems(Alignment.CENTER);
        setJustifyContentMode(JustifyContentMode.CENTER);
        formulario.setAction("login");
        formulario.setForgotPasswordButtonVisible(false);
        formulario.setI18n(textos());
        add(new H1("Plantão"), new Paragraph("UPA Vila Esperança · painel de pronto atendimento"), formulario);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent evento) {
        formulario.setError(evento.getLocation().getQueryParameters().getParameters().containsKey("error"));
    }

    private static LoginI18n textos() {
        LoginI18n textos = LoginI18n.createDefault();
        textos.getForm().setTitle("Entrar");
        textos.getForm().setUsername("Usuário");
        textos.getForm().setPassword("Senha");
        textos.getForm().setSubmit("Entrar");
        textos.getErrorMessage().setTitle("Usuário ou senha inválidos");
        textos.getErrorMessage().setMessage("Confira os dados e tente de novo.");
        return textos;
    }
}
