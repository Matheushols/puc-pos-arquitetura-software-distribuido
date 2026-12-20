package br.pucminas.balcao.bff;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * The services behind the app. The BFF reads only the fields it uses, which are the ones written in its Pact
 * contracts: the others can change without breaking it (section 13.5).
 */
@Component
public class Servicos {

    private final RestClient catalogo;
    private final RestClient estoque;
    private final RestClient descontos;
    private final RestClient pedidos;
    private final RestClient lojas;

    public Servicos(EnderecosProperties enderecos) {
        this.catalogo = cliente(enderecos.catalogoUrl(), enderecos.tempoLimite());
        this.estoque = cliente(enderecos.estoqueUrl(), enderecos.tempoLimite());
        this.descontos = cliente(enderecos.descontosUrl(), enderecos.tempoLimite());
        this.pedidos = cliente(enderecos.pedidosUrl(), enderecos.tempoLimiteDoPedido());
        this.lojas = cliente(enderecos.lojasUrl(), enderecos.tempoLimite());
    }

    private static RestClient cliente(String url, Duration tempoLimite) {
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofMillis(500)).build());
        fabrica.setReadTimeout(tempoLimite);
        return RestClient.builder().baseUrl(url).requestFactory(fabrica).build();
    }

    public record Produto(String sku, String nome, String classe, BigDecimal preco, boolean vendivelPeloApp,
                          boolean exigeReceita) {
    }

    public record Desconto(String sku, BigDecimal percentual) {
    }

    public record Descontos(List<Desconto> descontos, boolean descontoPendente) {

        static final Descontos SEM_RESPOSTA = new Descontos(List.of(), true);

        BigDecimal percentualDe(String sku) {
            return descontos.stream().filter(d -> d.sku().equals(sku)).map(Desconto::percentual).findFirst()
                    .orElse(BigDecimal.ZERO);
        }
    }

    public record Loja(int id, String nome, String cidadeUf) {
    }

    public List<Produto> produtos(List<String> skus) {
        return List.of(catalogo.get().uri("/api/produtos?skus={skus}", String.join(",", skus))
                .retrieve().body(Produto[].class));
    }

    public JsonNode disponibilidade(String sku, double lat, double lon) {
        return estoque.get().uri("/api/disponibilidade/{sku}?lat={lat}&lon={lon}", sku, lat, lon)
                .retrieve().body(JsonNode.class);
    }

    /** {@code clienteRef} is the encrypted CPF of the token: the BFF cannot read it. */
    public Descontos descontos(String clienteRef, List<String> skus) {
        return descontos.get().uri("/descontos?cliente={cliente}&skus={skus}", clienteRef, String.join(",", skus))
                .retrieve().body(Descontos.class);
    }

    public ObjectNode criarPedido(Object pedido, String token, String chave) {
        return pedidos.post().uri("/pedidos").headers(cabecalhos -> {
            cabecalhos.setBearerAuth(token);
            if (chave != null) {
                cabecalhos.set("Idempotency-Key", chave);
            }
        }).body(pedido).retrieve().body(ObjectNode.class);
    }

    public List<ObjectNode> pedidos(String token) {
        return List.of(pedidos.get().uri("/pedidos").headers(c -> c.setBearerAuth(token)).retrieve().body(ObjectNode[].class));
    }

    public ObjectNode pedido(UUID id, String token) {
        return pedidos.get().uri("/pedidos/{id}", id).headers(c -> c.setBearerAuth(token)).retrieve().body(ObjectNode.class);
    }

    public void cancelar(UUID id, String token) {
        pedidos.post().uri("/pedidos/{id}/cancelamento", id).headers(c -> c.setBearerAuth(token))
                .retrieve().toBodilessEntity();
    }

    public List<Loja> lojas() {
        return List.of(lojas.get().uri("/api/lojas").retrieve().body(Loja[].class));
    }
}
