package br.pucminas.plantao.ui.views;

import com.vaadin.flow.component.dependency.StyleSheet;
import br.pucminas.plantao.apresentacao.tv.TvSalaEsperaViewModel;
import br.pucminas.plantao.ui.vinculo.Vinculos;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.util.Optional;

/**
 * RF09: the waiting-room TV, full screen. Ticket and room in large type, the last calls below, and a sound on
 * every call. It binds only to properties without personal data (section 18).
 */
@StyleSheet("context://css/plantao.css")
@Route("tv")
@PageTitle("Chamadas · Plantão")
@RolesAllowed("TV")
public class TvSalaEsperaView extends VerticalLayout {

    /** Browsers only play sound after a click on the page, so the TV has a button to switch it on. */
    private static final String BIP = """
            const contexto = window.plantaoAudio || (window.plantaoAudio = new AudioContext());
            [0, 0.5].forEach(atraso => {
              const oscilador = contexto.createOscillator();
              const volume = contexto.createGain();
              oscilador.frequency.value = 880;
              volume.gain.value = 0.3;
              oscilador.connect(volume).connect(contexto.destination);
              oscilador.start(contexto.currentTime + atraso);
              oscilador.stop(contexto.currentTime + atraso + 0.35);
            });""";

    /** Keeps the TV session alive (section 18: only the TV does not expire). */
    private static final int MANTER_SESSAO_MS = 60_000;

    private final TvSalaEsperaViewModel vm;
    private final Vinculos vinculos = new Vinculos();

    public TvSalaEsperaView(TvSalaEsperaViewModel vm) {
        this.vm = vm;
        addClassName("tv");
        setSizeFull();

        Span senha = new Span();
        senha.addClassName("tv-senha");
        Span consultorio = new Span();
        consultorio.addClassName("tv-consultorio");
        Div ultimas = new Div();
        ultimas.addClassName("tv-ultimas");
        Button som = new Button("Ativar aviso sonoro", clique -> tocar(clique.getSource().getUI()));
        som.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        som.addClickListener(clique -> som.setVisible(false));

        add(linha("SENHA", senha), linha("CONSULTÓRIO", consultorio), new Span("Últimas chamadas:"), ultimas, som);

        vinculos.texto(vm.senhaAtual(), senha);
        vinculos.texto(vm.consultorioAtual(), consultorio);
        vinculos.lista(vm.ultimasChamadas(), chamadas -> {
            ultimas.removeAll();
            chamadas.forEach(chamada -> ultimas.add(new Span(chamada)));
        });
        vinculos.ao(vm.tocarAviso(), tocar -> {
            if (Boolean.TRUE.equals(tocar)) {
                tocar(getUI());
                vm.avisoTocado();
            }
        });
    }

    private static Div linha(String rotulo, Span valor) {
        Span titulo = new Span(rotulo);
        titulo.addClassName("tv-rotulo");
        Div linha = new Div(titulo, valor);
        linha.addClassName("tv-linha");
        return linha;
    }

    private static void tocar(Optional<UI> ui) {
        ui.ifPresent(tela -> tela.getPage().executeJs(BIP));
    }

    @Override
    protected void onAttach(AttachEvent evento) {
        evento.getUI().setPollInterval(MANTER_SESSAO_MS);
        vinculos.ativar(evento.getUI());
        vm.ativar();
    }

    @Override
    protected void onDetach(DetachEvent evento) {
        vinculos.desativar();
        vm.desativar();
    }
}
