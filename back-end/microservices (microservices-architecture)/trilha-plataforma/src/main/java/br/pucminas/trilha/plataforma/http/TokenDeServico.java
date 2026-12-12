package br.pucminas.trilha.plataforma.http;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Client credentials grant of the confidential client {@code trilha-servicos} (section 19.1). The token is kept until
 * 30 seconds before it expires, so a call does not pay a round trip to Keycloak every time.
 */
public class TokenDeServico implements FornecedorDeToken {

    private static final Duration MARGEM = Duration.ofSeconds(30);

    private final RestClient keycloak;
    private final ServicoClienteProperties credenciais;
    private final Clock relogio;
    private String token;
    private Instant validoAte = Instant.MIN;

    public TokenDeServico(ServicoClienteProperties credenciais, Clock relogio) {
        this.credenciais = credenciais;
        this.relogio = relogio;
        this.keycloak = RestClient.builder().requestFactory(ClienteInterno.fabrica(Duration.ofSeconds(3))).build();
    }

    @Override
    public synchronized String token() {
        if (relogio.instant().isAfter(validoAte)) {
            renovar();
        }
        return token;
    }

    private void renovar() {
        MultiValueMap<String, String> formulario = new LinkedMultiValueMap<>();
        formulario.add("grant_type", "client_credentials");
        formulario.add("client_id", credenciais.clientId());
        formulario.add("client_secret", credenciais.clientSecret());
        JsonNode resposta = keycloak.post().uri(credenciais.tokenUri())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(formulario)
                .retrieve()
                .body(JsonNode.class);
        if (resposta == null || !resposta.hasNonNull("access_token")) {
            throw new IllegalStateException("O Keycloak não devolveu um token de serviço.");
        }
        token = resposta.get("access_token").asText();
        validoAte = relogio.instant().plusSeconds(resposta.path("expires_in").asLong(60)).minus(MARGEM);
    }
}
