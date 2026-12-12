package br.pucminas.trilha.plataforma.http;

import br.pucminas.trilha.plataforma.rastreamento.Correlacao;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

/**
 * The two synchronous calls between services (section 9.5) go through here: a short time limit, the service's own
 * token and the correlation id. The circuit breaker stays with the caller, which knows what to do when it opens.
 */
public final class ClienteInterno {

    private ClienteInterno() {
    }

    public static RestClient criar(String urlBase, Duration tempoLimite, FornecedorDeToken token) {
        return RestClient.builder()
                .baseUrl(urlBase)
                .requestFactory(fabrica(tempoLimite))
                .requestInterceptor((pedido, corpo, execucao) -> {
                    pedido.getHeaders().setBearerAuth(token.token());
                    pedido.getHeaders().set(Correlacao.CABECALHO, Correlacao.atual().toString());
                    return execucao.execute(pedido, corpo);
                })
                .defaultHeader(HttpHeaders.ACCEPT, "application/json")
                .build();
    }

    static ClientHttpRequestFactory fabrica(Duration tempoLimite) {
        HttpClient cliente = HttpClient.newBuilder().connectTimeout(tempoLimite).build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(cliente);
        fabrica.setReadTimeout(tempoLimite);
        return fabrica;
    }
}
