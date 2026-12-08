package br.pucminas.volta.carteira.api;

import br.pucminas.volta.carteira.aplicacao.PixProperties;
import br.pucminas.volta.carteira.aplicacao.Saques;
import br.pucminas.volta.carteira.aplicacao.WebhookNaoAutenticadoException;
import br.pucminas.volta.carteira.dominio.Saque;
import br.pucminas.volta.carteira.seguranca.AssinaturaDeWebhook;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/** The answer of the PIX provider (section 14.3), signed like the store webhooks. */
@RestController
public class PixWebhookController {

    private final Saques saques;
    private final PixProperties propriedades;
    private final ObjectMapper json;

    public PixWebhookController(Saques saques, PixProperties propriedades, ObjectMapper json) {
        this.saques = saques;
        this.propriedades = propriedades;
        this.json = json;
    }

    public enum ResultadoPix { PAGO, FALHOU }

    public record RetornoPix(String idPix, ResultadoPix status, String motivo) {
    }

    public record SaqueConcluido(String idPix, String status) {
    }

    @PostMapping("/api/v1/pix/webhook")
    public SaqueConcluido receber(
            @RequestHeader(name = AssinaturaDeWebhook.CABECALHO_TIMESTAMP, required = false) String timestamp,
            @RequestHeader(name = AssinaturaDeWebhook.CABECALHO_ASSINATURA, required = false) String assinatura,
            @RequestBody String corpo) throws JsonProcessingException {
        if (!AssinaturaDeWebhook.confere(propriedades.segredoWebhook(), timestamp, assinatura, corpo, Instant.now(),
                propriedades.toleranciaAssinatura())) {
            throw new WebhookNaoAutenticadoException("Assinatura do provedor PIX ausente, inválida ou expirada.");
        }
        RetornoPix retorno = json.readValue(corpo, RetornoPix.class);
        Saque saque = saques.concluir(retorno.idPix(), retorno.status() == ResultadoPix.PAGO, retorno.motivo());
        return new SaqueConcluido(saque.idPix(), saque.status().name());
    }
}
