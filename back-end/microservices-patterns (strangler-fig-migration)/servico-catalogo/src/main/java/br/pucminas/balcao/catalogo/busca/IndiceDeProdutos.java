package br.pucminas.balcao.catalogo.busca;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The {@code produtos} index (section 9.4). Product and price come from two tables, so each one updates its own
 * fields, and only when its position in the log is newer than the one already indexed.
 */
@Component("indice")
public class IndiceDeProdutos implements HealthIndicator {

    private static final String INDICE = "/produtos";
    private static final String ATUALIZAR_SE_MAIS_NOVO = """
            if (ctx._source[params.versao] != null && ctx._source[params.versao] >= params.posicao) { ctx.op = 'none' }
            else { ctx._source.putAll(params.campos); ctx._source[params.versao] = params.posicao }""";
    private static final List<Map<String, Object>> A_VENDA = List.of(Map.of("term", Map.of("ativo", true)),
            Map.of("exists", Map.of("field", "nome")), Map.of("exists", Map.of("field", "preco")));

    private final RestClient opensearch;

    public IndiceDeProdutos(@Value("${balcao.opensearch-url}") String url) {
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(1)).build());
        fabrica.setReadTimeout(Duration.ofSeconds(5));
        this.opensearch = RestClient.builder().baseUrl(url).requestFactory(fabrica).build();
        criarSeNaoExistir();
    }

    private void criarSeNaoExistir() {
        try {
            opensearch.put().uri(INDICE).contentType(MediaType.APPLICATION_JSON)
                    .body(new ClassPathResource("produtos-indice.json")).retrieve().toBodilessEntity();
        } catch (HttpClientErrorException.BadRequest erro) {
            if (!erro.getResponseBodyAsString().contains("resource_already_exists_exception")) {
                throw erro;
            }
        }
    }

    public void atualizarProduto(String sku, Map<String, Object> campos, long posicao) {
        atualizar(sku, campos, "versaoProduto", posicao);
    }

    public void atualizarPreco(String sku, Map<String, Object> campos, long posicao) {
        atualizar(sku, campos, "versaoPreco", posicao);
    }

    private void atualizar(String sku, Map<String, Object> campos, String versao, long posicao) {
        opensearch.post().uri(INDICE + "/_update/{sku}?retry_on_conflict=5", sku)
                .body(Map.of("scripted_upsert", true, "upsert", Map.of(),
                        "script", Map.of("lang", "painless", "source", ATUALIZAR_SE_MAIS_NOVO,
                                "params", Map.of("versao", versao, "posicao", posicao, "campos", campos))))
                .retrieve().toBodilessEntity();
    }

    public record Pagina(long total, List<Produto> produtos) {
    }

    /** RF01: every word must match in some field, with one or two typos allowed as the word gets longer. */
    public Pagina buscar(String texto, int pagina, int tamanho) {
        Map<String, Object> palavras = Map.of("multi_match", Map.of("query", texto, "operator", "and",
                "fuzziness", "AUTO", "prefix_length", 1,
                "fields", List.of("nome^3", "principioAtivo^2", "marca^2", "indicacoes")));
        return consultar(Map.of("bool", Map.of("must", palavras, "filter", A_VENDA)), pagina * tamanho, tamanho);
    }

    public List<Produto> porSku(List<String> skus) {
        List<Object> filtros = new ArrayList<>(A_VENDA);
        filtros.add(Map.of("ids", Map.of("values", skus)));
        return consultar(Map.of("bool", Map.of("filter", filtros)), 0, skus.size()).produtos();
    }

    public Optional<Produto> porSku(String sku) {
        return porSku(List.of(sku)).stream().findFirst();
    }

    private Pagina consultar(Map<String, Object> consulta, int inicio, int tamanho) {
        JsonNode resposta = opensearch.post().uri(INDICE + "/_search")
                .body(Map.of("query", consulta, "from", inicio, "size", tamanho)).retrieve().body(JsonNode.class);
        List<Produto> produtos = new ArrayList<>();
        resposta.path("hits").path("hits").forEach(achado -> produtos.add(produto(achado.path("_source"))));
        return new Pagina(resposta.path("hits").path("total").path("value").asLong(), produtos);
    }

    private static Produto produto(JsonNode fonte) {
        return new Produto(fonte.path("sku").asText(), fonte.path("nome").asText(),
                fonte.path("principioAtivo").asText(null), fonte.path("marca").asText(null),
                ClasseDispensacao.valueOf(fonte.path("classe").asText()), fonte.path("preco").decimalValue());
    }

    @Override
    public Health health() {
        try {
            opensearch.get().uri(INDICE + "/_count").retrieve().toBodilessEntity();
            return Health.up().build();
        } catch (RestClientException erro) {
            return Health.down().build();
        }
    }
}
