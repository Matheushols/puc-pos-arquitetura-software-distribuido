package br.pucminas.aval.clientes.identidade;

import br.pucminas.aval.api.clientes.ResultadoIdentidade;
import br.pucminas.aval.clientes.ClientesProperties;
import br.pucminas.aval.comum.erros.IndisponivelException;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.UUID;

/**
 * The external identity provider. In a real integration the document and the selfie would go to it; here only how
 * many were sent goes, and the provider keeps the images (section 17).
 */
@Component
public class ProvedorIdentidade {

    private final RestClient http;

    public ProvedorIdentidade(ClientesProperties propriedades) {
        var fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(2));
        fabrica.setReadTimeout(Duration.ofSeconds(5));
        this.http = RestClient.builder().baseUrl(propriedades.identidadeUrl()).requestFactory(fabrica).build();
    }

    public Verificacao verificar(UUID clienteId, int documentosEnviados) {
        try {
            Resposta resposta = http.post().uri("/v1/verificacoes")
                    .body(new Pedido(clienteId, documentosEnviados))
                    .retrieve().body(Resposta.class);
            if (resposta == null) {
                throw new IndisponivelException("O provedor de identidade respondeu sem corpo.");
            }
            return new Verificacao(new ResultadoIdentidade(resposta.aprovada(), resposta.motivo()), resposta.referencia());
        } catch (RestClientException e) {
            throw new IndisponivelException("Provedor de identidade indisponível.", e);
        }
    }

    public record Verificacao(ResultadoIdentidade resultado, String referencia) {
    }

    record Pedido(UUID clienteId, int documentos) {
    }

    record Resposta(boolean aprovada, String motivo, String referencia) {
    }
}
