package br.pucminas.volta.carteira.pix;

import br.pucminas.volta.carteira.aplicacao.Saques;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Section 14.3: SOLICITADO becomes EM_PROCESSAMENTO when the withdrawal is handed to the provider. */
@Component
class EnvioDeSaques {

    private final Saques saques;

    EnvioDeSaques(Saques saques) {
        this.saques = saques;
    }

    @Scheduled(fixedDelayString = "${volta.pix.intervalo-envio-ms:500}")
    void enviar() {
        saques.enviarSolicitados();
    }
}
