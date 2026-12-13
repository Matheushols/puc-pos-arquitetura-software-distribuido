package br.pucminas.plantao.ui;

import com.github.mvysny.kaributesting.v10.MockVaadin;
import com.github.mvysny.kaributesting.v10.Routes;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

/**
 * Section 19.1: Karibu Testing mounts the Views on the server, in a simulated UI, with no browser. Changes made
 * through {@code ui.access} are applied by a client round trip, as push would deliver them.
 */
public abstract class TelaDeTeste {

    @BeforeEach
    void montarUi() {
        MockVaadin.setup(new Routes());
    }

    @AfterEach
    void desmontarUi() {
        MockVaadin.tearDown();
    }

    protected static <T extends Component> T abrir(T tela) {
        UI.getCurrent().add(tela);
        idaEVolta();
        return tela;
    }

    /** What push does in the browser: the queued changes reach the components. */
    protected static void idaEVolta() {
        MockVaadin.clientRoundtrip();
    }
}
