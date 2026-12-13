package br.pucminas.plantao.ui.layout;

import com.vaadin.flow.component.dependency.StyleSheet;
import br.pucminas.plantao.ui.views.IndicadoresView;
import br.pucminas.plantao.ui.views.PainelFilaView;
import br.pucminas.plantao.ui.views.RecepcaoView;
import br.pucminas.plantao.ui.views.TriagemView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.applayout.AppLayout;
import com.vaadin.flow.component.applayout.DrawerToggle;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.sidenav.SideNav;
import com.vaadin.flow.component.sidenav.SideNavItem;
import com.vaadin.flow.server.auth.AccessAnnotationChecker;
import com.vaadin.flow.spring.security.AuthenticationContext;

/**
 * The frame of the staff screens: the menu shows only the screens the profile may open, and "Trocar usuário"
 * signs out quickly on a shared computer (section 18).
 */
@StyleSheet("context://css/plantao.css")
public class LayoutPrincipal extends AppLayout {

    public LayoutPrincipal(AuthenticationContext autenticacao, AccessAnnotationChecker acesso) {
        Span titulo = new Span("Plantão · UPA Vila Esperança");
        titulo.addClassName("titulo-app");
        Span usuario = new Span(autenticacao.getPrincipalName().orElse(""));
        usuario.addClassName("usuario");
        Button sair = new Button("Trocar usuário", VaadinIcon.SIGN_OUT.create(), clique -> autenticacao.logout());
        sair.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        HorizontalLayout barra = new HorizontalLayout(titulo, usuario, sair);
        barra.addClassName("barra");
        barra.setAlignItems(HorizontalLayout.Alignment.CENTER);
        addToNavbar(new DrawerToggle(), barra);

        SideNav menu = new SideNav();
        adicionarSePermitido(menu, acesso, "Recepção", RecepcaoView.class, VaadinIcon.USER_CARD);
        adicionarSePermitido(menu, acesso, "Triagem", TriagemView.class, VaadinIcon.STETHOSCOPE);
        adicionarSePermitido(menu, acesso, "Painel da equipe", PainelFilaView.class, VaadinIcon.LIST_OL);
        adicionarSePermitido(menu, acesso, "Indicadores", IndicadoresView.class, VaadinIcon.BAR_CHART);
        addToDrawer(menu);
        setPrimarySection(Section.NAVBAR);
    }

    private static void adicionarSePermitido(SideNav menu, AccessAnnotationChecker acesso, String rotulo,
                                             Class<? extends Component> view, VaadinIcon icone) {
        if (acesso.hasAccess(view)) {
            menu.addItem(new SideNavItem(rotulo, view, icone.create()));
        }
    }
}
