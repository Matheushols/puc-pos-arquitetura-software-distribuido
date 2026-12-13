package br.pucminas.plantao.ui.views;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.security.AuthenticationContext;
import jakarta.annotation.security.PermitAll;

import java.util.LinkedHashMap;
import java.util.Map;

/** After signing in, each profile goes to its own screen; the TV user goes straight to the TV. */
@Route("")
@PermitAll
public class InicioView extends Div implements BeforeEnterObserver {

    private static final Map<String, Class<? extends Component>> TELA_DO_PERFIL = new LinkedHashMap<>();

    static {
        TELA_DO_PERFIL.put("TV", TvSalaEsperaView.class);
        TELA_DO_PERFIL.put("RECEPCAO", RecepcaoView.class);
        TELA_DO_PERFIL.put("ENFERMEIRO", TriagemView.class);
        TELA_DO_PERFIL.put("MEDICO", PainelFilaView.class);
        TELA_DO_PERFIL.put("COORDENADOR", PainelFilaView.class);
    }

    private final transient AuthenticationContext autenticacao;

    public InicioView(AuthenticationContext autenticacao) {
        this.autenticacao = autenticacao;
    }

    @Override
    public void beforeEnter(BeforeEnterEvent evento) {
        TELA_DO_PERFIL.entrySet().stream()
                .filter(perfil -> autenticacao.hasRole(perfil.getKey()))
                .findFirst()
                .ifPresentOrElse(perfil -> evento.forwardTo(perfil.getValue()),
                        () -> evento.forwardTo(LoginView.class));
    }
}
