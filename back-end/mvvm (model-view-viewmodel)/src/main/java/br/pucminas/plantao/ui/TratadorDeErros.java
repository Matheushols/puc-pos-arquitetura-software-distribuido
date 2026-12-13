package br.pucminas.plantao.ui;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.VaadinServiceInitListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Section 17: an unexpected error shows a generic notification. The detail goes to the log, which carries only
 * identifiers and the messages of the code, never patient data (section 18).
 */
@Component
class TratadorDeErros implements VaadinServiceInitListener {

    private static final Logger LOG = LoggerFactory.getLogger(TratadorDeErros.class);

    @Override
    public void serviceInit(ServiceInitEvent evento) {
        evento.getSource().addSessionInitListener(sessao -> sessao.getSession().setErrorHandler(erro -> {
            LOG.error("Erro inesperado numa tela", erro.getThrowable());
            UI ui = UI.getCurrent();
            if (ui != null) {
                ui.access(() -> Notification.show("Algo deu errado. Tente de novo; se continuar, avise a TI.",
                        5000, Notification.Position.TOP_CENTER).addThemeVariants(NotificationVariant.LUMO_ERROR));
            }
        }));
    }
}
