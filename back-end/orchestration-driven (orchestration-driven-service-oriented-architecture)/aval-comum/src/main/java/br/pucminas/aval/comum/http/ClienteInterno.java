package br.pucminas.aval.comum.http;

import br.pucminas.aval.api.Cabecalhos;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/** RestClient for the internal routes of another service: base URL, service key and short timeouts. */
public final class ClienteInterno {

    private ClienteInterno() {
    }

    public static RestClient para(String urlBase, String chaveServico, Duration tempoLimite) {
        var fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(tempoLimite);
        fabrica.setReadTimeout(tempoLimite);
        return RestClient.builder()
                .baseUrl(urlBase)
                .requestFactory(fabrica)
                .defaultHeader(Cabecalhos.CHAVE_SERVICO, chaveServico)
                .build();
    }
}
