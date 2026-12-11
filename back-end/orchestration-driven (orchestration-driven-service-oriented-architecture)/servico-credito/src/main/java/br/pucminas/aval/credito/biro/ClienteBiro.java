package br.pucminas.aval.credito.biro;

import br.pucminas.aval.api.credito.ResultadoBiro;
import br.pucminas.aval.comum.erros.IndisponivelException;
import br.pucminas.aval.credito.CreditoProperties;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;

/** The external credit bureau. Any failure is "unavailable": the orchestrator's activity retries it. */
@Component
public class ClienteBiro {

    private final RestClient http;

    public ClienteBiro(CreditoProperties propriedades) {
        var fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(2));
        fabrica.setReadTimeout(Duration.ofSeconds(5));
        this.http = RestClient.builder().baseUrl(propriedades.biroUrl()).requestFactory(fabrica).build();
    }

    public ResultadoBiro consultar(String cpf) {
        try {
            RespostaBiro resposta = http.get().uri("/v1/score/{cpf}", cpf).retrieve().body(RespostaBiro.class);
            if (resposta == null) {
                throw new IndisponivelException("O birô respondeu sem corpo.");
            }
            return new ResultadoBiro(true, resposta.score(), resposta.restricao());
        } catch (RestClientException e) {
            throw new IndisponivelException("Birô de crédito indisponível.", e);
        }
    }

    record RespostaBiro(int score, boolean restricao) {
    }
}
