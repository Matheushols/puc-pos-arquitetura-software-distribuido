package br.pucminas.hospeda.api.dto;

import br.pucminas.hospeda.webhooks.AssinaturaWebhook;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** A webhook subscription. The secret only comes in the creation response. */
public record AssinaturaDTO(UUID id, String url, List<String> eventos, String segredo, Instant criadaEm,
                            Instant suspensaAte, @JsonProperty("_links") Map<String, Link> links) {

    public static AssinaturaDTO de(AssinaturaWebhook assinatura, String segredo) {
        return new AssinaturaDTO(assinatura.id(), assinatura.url(), List.copyOf(assinatura.eventos()), segredo,
                assinatura.criadaEm(), assinatura.suspensaAte(),
                Map.of("self", Link.para("/v1/webhooks/" + assinatura.id())));
    }
}
