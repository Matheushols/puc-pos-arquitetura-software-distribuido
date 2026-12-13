package br.pucminas.plantao.ui.componentes;

import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;

/** A refusal of the model, shown for a few seconds at the top of the screen. */
public final class Avisos {

    private Avisos() {
    }

    public static void mostrar(String mensagem) {
        if (mensagem == null || mensagem.isBlank()) {
            return;
        }
        Notification aviso = Notification.show(mensagem, 5000, Notification.Position.TOP_CENTER);
        aviso.addThemeVariants(NotificationVariant.LUMO_WARNING);
    }
}
