package br.pucminas.bloco.adaptadores.saida.boleto;

import br.pucminas.bloco.casosdeuso.portas.BoletoRegistrado;
import br.pucminas.bloco.casosdeuso.portas.GeradorBoletos;
import br.pucminas.bloco.entidades.Cobranca;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Translates a charge into the provider's format and back. Only this class knows the provider: changing banks is a
 * new adapter and a different bean in the configuration (section 10.1).
 */
public class GeradorBoletosHttp implements GeradorBoletos {

    /** The provider's request: amounts in cents, the charge id as "seu número". */
    record PedidoDeRegistro(@JsonProperty("seu_numero") String seuNumero,
                            @JsonProperty("valor_centavos") long valorCentavos,
                            String vencimento,
                            @JsonProperty("pagador") String pagador) {
    }

    record RespostaDeRegistro(@JsonProperty("nosso_numero") String nossoNumero,
                              @JsonProperty("linha_digitavel") String linhaDigitavel) {
    }

    private final URI url;
    private final HttpClient http;
    private final ObjectMapper json = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    public GeradorBoletosHttp(String url) {
        this.url = URI.create(url);
        // HTTP/1.1: the JDK client tries an h2c upgrade on POST, which the WireMock Jetty resets.
        this.http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(2)).build();
    }

    @Override
    public BoletoRegistrado registrar(Cobranca cobranca) {
        try {
            HttpResponse<String> resposta = http.send(HttpRequest.newBuilder(url)
                            .timeout(Duration.ofSeconds(10))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(pedido(cobranca))))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            if (resposta.statusCode() / 100 != 2) {
                throw new ProvedorDeBoletoIndisponivel("provedor respondeu " + resposta.statusCode());
            }
            RespostaDeRegistro registro = json.readValue(resposta.body(), RespostaDeRegistro.class);
            return new BoletoRegistrado(registro.nossoNumero(), registro.linhaDigitavel());
        } catch (IOException e) {
            throw new ProvedorDeBoletoIndisponivel(e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ProvedorDeBoletoIndisponivel("interrompido");
        }
    }

    private static PedidoDeRegistro pedido(Cobranca cobranca) {
        long centavos = cobranca.total().valor().movePointRight(2).setScale(0).longValueExact();
        return new PedidoDeRegistro(cobranca.id().toString(), centavos, cobranca.vencimento().toString(),
                cobranca.unidade().toString());
    }

    /** The provider failed: the whole issuing is rolled back and can be repeated. */
    public static class ProvedorDeBoletoIndisponivel extends RuntimeException {
        public ProvedorDeBoletoIndisponivel(String mensagem) {
            super("provedor de boleto indisponível: " + mensagem);
        }
    }
}
