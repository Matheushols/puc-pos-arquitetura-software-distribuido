package br.pucminas.navalha.pixsimulado;

import br.pucminas.navalha.AssinaturaHmac;
import br.pucminas.navalha.NavalhaProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Stands in for the PIX provider (section 3.2: the payment is simulated). The "pay" button of the deposit page
 * comes here, and this calls the webhook over HTTP with a signed body, the way a real provider would.
 */
@Controller
@ConditionalOnProperty(name = "navalha.pix.simulado", havingValue = "true")
class PixSimuladoController {

    private final ObjectMapper json;
    private final String segredo;
    private final RestClient webhook;

    PixSimuladoController(ObjectMapper json, NavalhaProperties propriedades, RestClient.Builder clientes,
                          @Value("${server.port:8080}") int porta) {
        this.json = json;
        this.segredo = propriedades.pix().segredoWebhook();
        this.webhook = clientes.baseUrl("http://localhost:" + porta).build();
    }

    @PostMapping("/pix-simulado/pagar")
    String pagar(@RequestParam String idPix, @RequestParam BigDecimal valor, @RequestParam String voltar)
            throws JsonProcessingException {
        String corpo = json.writeValueAsString(Map.of("idPix", idPix, "valor", valor, "status", "PAGO"));
        webhook.post().uri("/webhooks/pix")
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-Assinatura", AssinaturaHmac.assinar(segredo, corpo))
                .body(corpo)
                .retrieve()
                .toBodilessEntity();
        return "redirect:" + (voltar.startsWith("/s/") ? voltar : "/");
    }
}
