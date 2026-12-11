package br.pucminas.aval.pagamentos.pix;

import br.pucminas.aval.comum.erros.IndisponivelException;
import br.pucminas.aval.pagamentos.PagamentosProperties;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.Duration;

/**
 * The external PIX provider. A 422 is a definitive failure (missing key, closed account, another holder: RN15);
 * anything else that is not a payment is temporary and becomes a 503, which the activity retries.
 */
@Component
public class ProvedorPix {

    private final RestClient http;

    public ProvedorPix(PagamentosProperties propriedades) {
        var fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(2));
        fabrica.setReadTimeout(Duration.ofSeconds(10));
        this.http = RestClient.builder().baseUrl(propriedades.pixUrl()).requestFactory(fabrica).build();
    }

    public Transferencia transferir(String chave, String cpf, BigDecimal valor, String idempotencia) {
        try {
            Pago pago = http.post().uri("/v1/transferencias")
                    .body(new Pedido(chave, cpf, valor, idempotencia))
                    .retrieve().body(Pago.class);
            if (pago == null || pago.idFimAFim() == null) {
                throw new IndisponivelException("O provedor PIX respondeu sem a confirmação.");
            }
            return Transferencia.paga(pago.idFimAFim());
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().isSameCodeAs(HttpStatusCode.valueOf(422))) {
                Recusa recusa = e.getResponseBodyAs(Recusa.class);
                return Transferencia.recusada(recusa == null ? "RECUSADA" : recusa.codigo() + ": " + recusa.mensagem());
            }
            throw new IndisponivelException("O provedor PIX recusou a chamada (" + e.getStatusCode() + ").", e);
        } catch (RestClientException e) {
            throw new IndisponivelException("Provedor PIX indisponível.", e);
        }
    }

    public record Transferencia(boolean paga, String idFimAFim, String motivo) {

        static Transferencia paga(String idFimAFim) {
            return new Transferencia(true, idFimAFim, null);
        }

        static Transferencia recusada(String motivo) {
            return new Transferencia(false, null, motivo);
        }
    }

    record Pedido(String chave, String cpf, BigDecimal valor, String idempotencia) {
    }

    record Pago(String status, String idFimAFim) {
    }

    record Recusa(String codigo, String mensagem) {
    }
}
