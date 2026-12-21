package br.pucminas.largada.inscricoes.pagamentos;

import br.pucminas.largada.inscricoes.dominio.Meio;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.UUID;

/**
 * The only call between services of Largada. Retries and time limit live in the mesh (section 11.3); a retry is
 * harmless because Pagamentos answers the same charge for the same entry.
 */
@Component
public class ClienteDePagamentos {

    private final RestClient http;

    ClienteDePagamentos(RestClient.Builder construtor, @Value("${largada.pagamentos-url}") String endereco) {
        HttpClient cliente = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(1)).build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(cliente);
        fabrica.setReadTimeout(Duration.ofSeconds(5));
        this.http = construtor.baseUrl(endereco).requestFactory(fabrica).build();
    }

    public record Cobranca(String idExterno, String qrCode, String status) {
    }

    record PedidoDeCobranca(UUID inscricaoId, BigDecimal valor, Meio meio) {
    }

    public Cobranca cobrar(UUID inscricaoId, BigDecimal valor, Meio meio) {
        try {
            return http.post().uri("/interno/cobrancas").body(new PedidoDeCobranca(inscricaoId, valor, meio))
                    .retrieve().body(Cobranca.class);
        } catch (RestClientException erro) {
            throw new PagamentosIndisponiveisException(erro);
        }
    }
}
