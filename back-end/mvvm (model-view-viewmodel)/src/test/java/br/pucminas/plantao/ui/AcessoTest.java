package br.pucminas.plantao.ui;

import br.pucminas.plantao.ui.views.HistoricoView;
import br.pucminas.plantao.ui.views.IndicadoresView;
import br.pucminas.plantao.ui.views.PainelFilaView;
import br.pucminas.plantao.ui.views.RecepcaoView;
import br.pucminas.plantao.ui.views.TriagemView;
import br.pucminas.plantao.ui.views.TvSalaEsperaView;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.server.auth.AccessAnnotationChecker;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.security.Principal;

import static org.assertj.core.api.Assertions.assertThat;

/** Section 15: who opens which screen, checked with the same annotation checker Vaadin uses when navigating. */
class AcessoTest {

    private final AccessAnnotationChecker verificador = new AccessAnnotationChecker();

    @ParameterizedTest(name = "{0} abre {1}: {2}")
    @CsvSource({
            "RECEPCAO, TriagemView, false",
            "RECEPCAO, RecepcaoView, true",
            "ENFERMEIRO, TriagemView, true",
            "ENFERMEIRO, PainelFilaView, false",
            "MEDICO, PainelFilaView, true",
            "MEDICO, IndicadoresView, false",
            "COORDENADOR, IndicadoresView, true",
            "COORDENADOR, HistoricoView, true",
            "MEDICO, HistoricoView, false",
            "TV, PainelFilaView, false",
            "TV, TvSalaEsperaView, true",
            "COORDENADOR, TvSalaEsperaView, false"})
    @DisplayName("T19: perfis e telas")
    void t19PerfilETela(String perfil, String tela, boolean permitido) {
        Principal usuario = () -> "alguem";

        assertThat(verificador.hasAccess(view(tela), usuario, perfil::equals)).isEqualTo(permitido);
    }

    private static Class<? extends Component> view(String nome) {
        return switch (nome) {
            case "RecepcaoView" -> RecepcaoView.class;
            case "TriagemView" -> TriagemView.class;
            case "PainelFilaView" -> PainelFilaView.class;
            case "IndicadoresView" -> IndicadoresView.class;
            case "HistoricoView" -> HistoricoView.class;
            case "TvSalaEsperaView" -> TvSalaEsperaView.class;
            default -> throw new IllegalArgumentException(nome);
        };
    }
}
