package br.pucminas.aval.contratos.assinatura;

import br.pucminas.aval.comum.erros.IndisponivelException;
import br.pucminas.aval.contratos.ContratosProperties;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.UUID;

/** The external e-signature provider. */
@Component
public class ProvedorAssinatura {

    private final RestClient http;

    public ProvedorAssinatura(ContratosProperties propriedades) {
        var fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(2));
        fabrica.setReadTimeout(Duration.ofSeconds(5));
        this.http = RestClient.builder().baseUrl(propriedades.assinaturaUrl()).requestFactory(fabrica).build();
    }

    public String criarEnvelope(UUID pedidoId, UUID contratoId) {
        Envelope envelope = chamar(() -> http.post().uri("/v1/envelopes")
                .body(new NovoEnvelope(pedidoId, contratoId)).retrieve().body(Envelope.class));
        return envelope.envelopeId();
    }

    /** Asked before trusting a callback (section 17): the provider says whether the envelope is really signed. */
    public boolean assinado(String envelopeId) {
        Envelope envelope = chamar(() -> http.get().uri("/v1/envelopes/{id}", envelopeId).retrieve().body(Envelope.class));
        return "ASSINADO".equals(envelope.status());
    }

    public void cancelar(String envelopeId) {
        chamar(() -> http.post().uri("/v1/envelopes/{id}/cancelamento", envelopeId).retrieve().toBodilessEntity());
    }

    private static <T> T chamar(java.util.function.Supplier<T> chamada) {
        try {
            T resposta = chamada.get();
            if (resposta == null) {
                throw new IndisponivelException("O provedor de assinatura respondeu sem corpo.");
            }
            return resposta;
        } catch (RestClientException e) {
            throw new IndisponivelException("Provedor de assinatura indisponível.", e);
        }
    }

    record NovoEnvelope(UUID pedidoId, UUID contratoId) {
    }

    record Envelope(String envelopeId, String status) {
    }
}
