package br.pucminas.balcao.estoque.legado;

import br.pucminas.balcao.estoque.comandos.Reserva;
import br.pucminas.balcao.estoque.comandos.Reservas;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * The pickup integration of section 18.6: the monolith owns the physical stock, so it is told what left the store.
 * The order identifies the request there, and a failure only means trying again in 30 seconds.
 */
@Component
public class SaidaFisica {

    private static final Logger LOG = LoggerFactory.getLogger(SaidaFisica.class);

    private final Reservas reservas;
    private final RestClient monolito;

    SaidaFisica(Reservas reservas, @Value("${balcao.monolito-url}") String url) {
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(1)).build());
        fabrica.setReadTimeout(Duration.ofSeconds(3));
        this.reservas = reservas;
        this.monolito = RestClient.builder().baseUrl(url).requestFactory(fabrica).build();
    }

    @Scheduled(fixedDelay = 1_000)
    public void registrar() {
        List<Reserva> saida = reservas.proximaSaidaFisica();
        while (!saida.isEmpty()) {
            try {
                enviar(saida);
                reservas.confirmarSaidaFisica(saida);
            } catch (RestClientException erro) {
                LOG.warn("Monólito não registrou a saída do pedido {}: nova tentativa em 30 s.",
                        saida.getFirst().pedidoId(), erro);
            }
            saida = reservas.proximaSaidaFisica();
        }
    }

    private void enviar(List<Reserva> saida) {
        Reserva primeira = saida.getFirst();
        monolito.post().uri("/integracao/retiradas").body(Map.of("pedidoId", primeira.pedidoId(),
                "loja", primeira.lojaId(),
                "itens", saida.stream().map(r -> Map.of("sku", r.sku(), "quantidade", r.quantidade())).toList()))
                .retrieve().toBodilessEntity();
    }
}
