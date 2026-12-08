package br.pucminas.volta.carteira.pix;

import br.pucminas.volta.carteira.aplicacao.PixProperties;
import br.pucminas.volta.carteira.aplicacao.ProvedorPix;
import br.pucminas.volta.carteira.seguranca.AssinaturaDeWebhook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * The simulated PIX provider (section 2). It accepts the payment, waits a moment and answers through the signed
 * webhook, like a real provider would. Keys ending in {@code @falha.pix} fail, to exercise the reversal (T22).
 * It retries its answer a few times, as providers do while the receiver is unavailable.
 */
@Component
public class ProvedorPixSimulado implements ProvedorPix {

    private static final Logger LOG = LoggerFactory.getLogger(ProvedorPixSimulado.class);
    static final String SUFIXO_QUE_FALHA = "@falha.pix";
    private static final int TENTATIVAS = 5;
    private static final Duration ENTRE_TENTATIVAS = Duration.ofSeconds(1);

    private final PixProperties propriedades;
    private final TaskScheduler agendador;
    private final Environment ambiente;
    private final RestClient http = RestClient.create();

    public ProvedorPixSimulado(PixProperties propriedades, TaskScheduler agendador, Environment ambiente) {
        this.propriedades = propriedades;
        this.agendador = agendador;
        this.ambiente = ambiente;
    }

    @Override
    public String enviar(UUID saqueId, BigDecimal valor, String chavePix) {
        String idPix = "E" + saqueId.toString().replace("-", "");
        boolean falha = chavePix.toLowerCase().endsWith(SUFIXO_QUE_FALHA);
        String corpo = falha
                ? "{\"idPix\":\"%s\",\"status\":\"FALHOU\",\"motivo\":\"Chave PIX não encontrada\"}".formatted(idPix)
                : "{\"idPix\":\"%s\",\"status\":\"PAGO\"}".formatted(idPix);
        responderDepois(corpo, 1, propriedades.atrasoRetorno());
        return idPix;
    }

    private void responderDepois(String corpo, int tentativa, Duration atraso) {
        // Wall-clock time on purpose: the scheduler does not follow the service clock that tests may move.
        agendador.schedule(() -> responder(corpo, tentativa), Instant.now().plus(atraso));
    }

    private void responder(String corpo, int tentativa) {
        long timestamp = Instant.now().getEpochSecond();
        try {
            http.post().uri(urlRetorno() + "/api/v1/pix/webhook")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(AssinaturaDeWebhook.CABECALHO_TIMESTAMP, String.valueOf(timestamp))
                    .header(AssinaturaDeWebhook.CABECALHO_ASSINATURA,
                            AssinaturaDeWebhook.assinar(propriedades.segredoWebhook(), timestamp, corpo))
                    .body(corpo)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            if (tentativa < TENTATIVAS) {
                responderDepois(corpo, tentativa + 1, ENTRE_TENTATIVAS);
            } else {
                LOG.warn("PIX simulado desistiu de avisar o resultado: {}", e.getMessage());
            }
        }
    }

    private String urlRetorno() {
        String configurada = propriedades.urlRetorno();
        return configurada == null || configurada.isBlank()
                ? "http://localhost:" + ambiente.getProperty("local.server.port", "8080")
                : configurada;
    }
}
