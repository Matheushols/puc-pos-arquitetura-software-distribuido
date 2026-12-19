package br.pucminas.garagem.precos.clientes;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** REST client with a deadline: a slow external service must not hold the whole query. */
public final class ClienteHttp {

    private ClienteHttp() {
    }

    public static RestClient criar(RestClient.Builder construtor, String url, Duration prazo) {
        HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(prazo).build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(prazo);
        return construtor.baseUrl(url).requestFactory(fabrica).build();
    }
}
