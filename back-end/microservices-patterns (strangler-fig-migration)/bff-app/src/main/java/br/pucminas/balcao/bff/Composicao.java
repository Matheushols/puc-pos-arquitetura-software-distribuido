package br.pucminas.balcao.bff;

import br.pucminas.balcao.bff.Servicos.Descontos;
import br.pucminas.balcao.bff.Servicos.Loja;
import br.pucminas.balcao.bff.Servicos.Produto;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.opentelemetry.context.Context;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * RF10: API composition. The parts of a screen are asked at the same time, and a part that fails is named in
 * {@code indisponivel} instead of taking the whole screen down (section 12.4).
 */
@Service
public class Composicao {

    private static final Logger LOG = LoggerFactory.getLogger(Composicao.class);

    private final Servicos servicos;
    // The wrapping carries the trace of the request to the parallel calls.
    private final ExecutorService paralelo = Context.taskWrapping(Executors.newVirtualThreadPerTaskExecutor());

    public Composicao(Servicos servicos) {
        this.servicos = servicos;
    }

    public record TelaDoProduto(Produto produto, JsonNode disponibilidade, BigDecimal percentualDesconto,
                                Boolean descontoPendente, List<String> indisponivel) {
    }

    public TelaDoProduto produto(String sku, double lat, double lon, String clienteRef) {
        CompletableFuture<Optional<List<Produto>>> produto = parte("produto", () -> servicos.produtos(List.of(sku)));
        CompletableFuture<Optional<JsonNode>> lojas =
                parte("disponibilidade", () -> servicos.disponibilidade(sku, lat, lon));
        CompletableFuture<Optional<Descontos>> desconto =
                parte("desconto", () -> servicos.descontos(clienteRef, List.of(sku)));

        List<String> faltou = new ArrayList<>();
        produto.join().or(() -> faltando(faltou, "produto"));
        lojas.join().or(() -> faltando(faltou, "disponibilidade"));
        desconto.join().or(() -> faltando(faltou, "desconto"));
        if (produto.join().filter(List::isEmpty).isPresent()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Produto não encontrado.");
        }
        return new TelaDoProduto(produto.join().map(List::getFirst).orElse(null), lojas.join().orElse(null),
                desconto.join().map(d -> d.percentualDe(sku)).orElse(null),
                desconto.join().map(Descontos::descontoPendente).orElse(null), faltou);
    }

    public record NovoPedido(int lojaId, List<Item> itens, String cartao, String autorizado) {
        public record Item(String sku, int quantidade) {
        }
    }

    private record PedidoComPrecos(int lojaId, String cartao, String autorizado, boolean descontoPendente,
                                   List<ItemComPreco> itens) {
    }

    private record ItemComPreco(String sku, String nome, int quantidade, BigDecimal precoUnitario,
                                BigDecimal percentualDesconto, String classe) {
    }

    /** The price comes from the Catálogo, never from the app. Without the discount, the order goes on (RN12). */
    public ObjectNode criarPedido(NovoPedido novo, String clienteRef, String token, String chave) {
        List<String> skus = novo.itens().stream().map(NovoPedido.Item::sku).distinct().toList();
        CompletableFuture<Optional<Descontos>> consulta = parte("desconto", () -> servicos.descontos(clienteRef, skus));
        Map<String, Produto> produtos = servicos.produtos(skus).stream()
                .collect(Collectors.toMap(Produto::sku, Function.identity()));
        List<String> desconhecidos = skus.stream().filter(sku -> !produtos.containsKey(sku)).toList();
        if (!desconhecidos.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Produto fora do catálogo: " + desconhecidos);
        }
        Descontos descontos = consulta.join().orElse(Descontos.SEM_RESPOSTA);
        List<ItemComPreco> itens = novo.itens().stream().map(item -> comPreco(item, produtos.get(item.sku()), descontos)).toList();
        ObjectNode pedido = servicos.criarPedido(new PedidoComPrecos(novo.lojaId(), novo.cartao(), novo.autorizado(),
                descontos.descontoPendente(), itens), token, chave);
        if (descontos.descontoPendente()) {
            pedido.put("mensagem", "O desconto do programa do laboratório está indisponível agora. Seu pedido segue pelo "
                    + "valor cheio, e vamos tentar aplicar o desconto na retirada. Você só paga o valor final.");
        }
        return pedido;
    }

    private static ItemComPreco comPreco(NovoPedido.Item item, Produto produto, Descontos descontos) {
        return new ItemComPreco(item.sku(), produto.nome(), item.quantidade(), produto.preco(),
                descontos.percentualDe(item.sku()), produto.classe());
    }

    /** Section 10.5: "my orders" joins Pedidos and Lojas here, not in a database. */
    public List<ObjectNode> pedidos(String token) {
        CompletableFuture<Optional<Map<Integer, Loja>>> lojas = parte("lojas", this::lojasPorId);
        List<ObjectNode> pedidos = servicos.pedidos(token);
        pedidos.forEach(pedido -> comLoja(pedido, lojas.join()));
        return pedidos;
    }

    public ObjectNode pedido(UUID id, String token) {
        CompletableFuture<Optional<Map<Integer, Loja>>> lojas = parte("lojas", this::lojasPorId);
        return comLoja(servicos.pedido(id, token), lojas.join());
    }

    private Map<Integer, Loja> lojasPorId() {
        return servicos.lojas().stream().collect(Collectors.toMap(Loja::id, Function.identity()));
    }

    private static ObjectNode comLoja(ObjectNode pedido, Optional<Map<Integer, Loja>> lojas) {
        Loja loja = lojas.map(todas -> todas.get(pedido.path("lojaId").asInt())).orElse(null);
        if (loja == null) {
            pedido.putArray("indisponivel").add("loja");
        } else {
            pedido.putObject("loja").put("id", loja.id()).put("nome", loja.nome()).put("cidadeUf", loja.cidadeUf());
        }
        return pedido;
    }

    private <T> CompletableFuture<Optional<T>> parte(String nome, Supplier<T> chamada) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return Optional.ofNullable(chamada.get());
            } catch (RestClientException erro) {
                LOG.warn("Parte \"{}\" da tela não respondeu: {}", nome, erro.getMessage());
                return Optional.empty();
            }
        }, paralelo);
    }

    private static <T> Optional<T> faltando(List<String> faltou, String parte) {
        faltou.add(parte);
        return Optional.empty();
    }
}
