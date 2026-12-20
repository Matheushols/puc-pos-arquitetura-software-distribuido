package br.pucminas.balcao.bff;

import au.com.dius.pact.consumer.MockServer;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.RequestResponsePact;
import au.com.dius.pact.core.model.annotations.Pact;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static au.com.dius.pact.consumer.dsl.LambdaDsl.newJsonArrayMinLike;
import static au.com.dius.pact.consumer.dsl.LambdaDsl.newJsonBody;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Section 13.5: what the BFF expects of each service, and nothing more. The result goes to contratos/pacts, and the
 * build of each provider is checked against it.
 */
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(pactVersion = PactSpecVersion.V3)
class ContratosTest {

    private static final String BFF = "bff-app";
    private static final String ARTERIS = "7891000100103";
    private static final String TOKEN = "token-da-juliana";
    private static final UUID PEDIDO = UUID.fromString("3f0c1d52-6a53-4c0e-9d0f-5a1b7c2e8f10");

    @Pact(provider = "catalogo", consumer = BFF)
    RequestResponsePact produtos(PactDslWithProvider pacto) {
        return pacto.given("o Arteris está no catálogo").uponReceiving("os produtos de um pedido")
                .method("GET").path("/api/produtos").query("skus=" + ARTERIS)
                .willRespondWith().status(200).body(newJsonArrayMinLike(1, lista -> lista.object(produto -> {
                    produto.stringValue("sku", ARTERIS);
                    produto.stringType("nome", "Arteris 50 mg, 30 comprimidos");
                    produto.stringMatcher("classe", "LIVRE|RECEITA_SIMPLES|ANTIMICROBIANO|CONTROLE_ESPECIAL", "RECEITA_SIMPLES");
                    produto.numberType("preco", new BigDecimal("89.9"));
                    produto.booleanType("vendivelPeloApp", true);
                    produto.booleanType("exigeReceita", true);
                })).build()).toPact();
    }

    @Test
    @PactTestFor(pactMethod = "produtos")
    void catalogo(MockServer servidor) {
        assertThat(bff(servidor).produtos(List.of(ARTERIS))).singleElement()
                .satisfies(produto -> assertThat(produto.preco()).isEqualByComparingTo("89.90"));
    }

    @Pact(provider = "estoque", consumer = BFF)
    RequestResponsePact disponibilidade(PactDslWithProvider pacto) {
        return pacto.given("a loja 12 tem Arteris").uponReceiving("as lojas perto da cliente")
                .method("GET").path("/api/disponibilidade/" + ARTERIS).query("lat=-3.7372&lon=-38.502")
                .willRespondWith().status(200).body(newJsonBody(corpo -> {
                    corpo.booleanType("consulteALoja", false);
                    corpo.minArrayLike("lojas", 1, loja -> {
                        loja.integerType("lojaId", 12);
                        loja.stringType("nome", "Balcão Aldeota");
                        loja.numberType("distanciaKm", new BigDecimal("1.2"));
                        loja.integerType("disponivel", 6);
                    });
                }).build()).toPact();
    }

    @Test
    @PactTestFor(pactMethod = "disponibilidade")
    void estoque(MockServer servidor) {
        assertThat(bff(servidor).disponibilidade(ARTERIS, -3.7372, -38.502).at("/lojas/0/disponivel").asInt()).isEqualTo(6);
    }

    @Pact(provider = "descontos", consumer = BFF)
    RequestResponsePact desconto(PactDslWithProvider pacto) {
        return pacto.given("a cliente tem desconto no Arteris").uponReceiving("os descontos da cliente")
                .method("GET").path("/descontos").query("cliente=referencia-cifrada&skus=" + ARTERIS)
                .willRespondWith().status(200).body(newJsonBody(corpo -> {
                    corpo.booleanType("descontoPendente", false);
                    corpo.minArrayLike("descontos", 1, desconto -> {
                        desconto.stringType("sku", ARTERIS);
                        desconto.numberType("percentual", 35);
                    });
                }).build()).toPact();
    }

    @Test
    @PactTestFor(pactMethod = "desconto")
    void descontos(MockServer servidor) {
        assertThat(bff(servidor).descontos("referencia-cifrada", List.of(ARTERIS)).percentualDe(ARTERIS))
                .isEqualByComparingTo("35");
    }

    @Pact(provider = "lojas", consumer = BFF)
    RequestResponsePact diretorio(PactDslWithProvider pacto) {
        return pacto.uponReceiving("o cadastro de lojas para o app").method("GET").path("/api/lojas")
                .willRespondWith().status(200).body(newJsonArrayMinLike(1, lista -> lista.object(loja -> {
                    loja.integerType("id", 12);
                    loja.stringType("nome", "Balcão Aldeota");
                    loja.stringType("cidadeUf", "Fortaleza/CE");
                })).build()).toPact();
    }

    @Test
    @PactTestFor(pactMethod = "diretorio")
    void lojas(MockServer servidor) {
        assertThat(bff(servidor).lojas()).extracting(Servicos.Loja::nome).containsExactly("Balcão Aldeota");
    }

    @Pact(provider = "pedidos", consumer = BFF)
    RequestResponsePact novoPedido(PactDslWithProvider pacto) {
        return pacto.uponReceiving("um pedido novo")
                .method("POST").path("/pedidos").matchHeader("Authorization", "Bearer .+", "Bearer " + TOKEN)
                .headers("Content-Type", "application/json", "Idempotency-Key", "chave-1").body(newJsonBody(corpo -> {
                    corpo.integerType("lojaId", 12);
                    corpo.stringType("cartao", "tok_ok");
                    corpo.stringType("autorizado", "João Nogueira");
                    corpo.booleanType("descontoPendente", false);
                    corpo.minArrayLike("itens", 1, item -> {
                        item.stringType("sku", ARTERIS);
                        item.stringType("nome", "Arteris 50 mg");
                        item.integerType("quantidade", 1);
                        item.numberType("precoUnitario", new BigDecimal("89.9"));
                        item.numberType("percentualDesconto", 35);
                        item.stringType("classe", "RECEITA_SIMPLES");
                    });
                }).build())
                .willRespondWith().status(202).body(newJsonBody(corpo -> {
                    corpo.uuid("id", PEDIDO);
                    corpo.stringMatcher("codigoRetirada", "[A-Z]\\d[A-Z]-\\d\\d", "K7M-42");
                    corpo.stringValue("status", "CRIADO");
                    corpo.numberType("total", new BigDecimal("58.44"));
                }).build()).toPact();
    }

    @Test
    @PactTestFor(pactMethod = "novoPedido")
    void criarPedido(MockServer servidor) {
        Composicao.ItemComPreco item = new Composicao.ItemComPreco(ARTERIS, "Arteris 50 mg", 1,
                new BigDecimal("89.90"), new BigDecimal("35"), "RECEITA_SIMPLES");
        Composicao.PedidoComPrecos pedido =
                new Composicao.PedidoComPrecos(12, "tok_ok", "João Nogueira", false, List.of(item));
        assertThat(bff(servidor).criarPedido(pedido, TOKEN, "chave-1").path("codigoRetirada").asText()).isEqualTo("K7M-42");
    }

    @Pact(provider = "pedidos", consumer = BFF)
    RequestResponsePact umPedido(PactDslWithProvider pacto) {
        return pacto.given("a Juliana tem um pedido confirmado").uponReceiving("um pedido da cliente")
                .method("GET").path("/pedidos/" + PEDIDO).matchHeader("Authorization", "Bearer .+", "Bearer " + TOKEN)
                .willRespondWith().status(200).body(newJsonBody(corpo -> {
                    corpo.stringValue("id", PEDIDO.toString());
                    corpo.integerType("lojaId", 12);
                    corpo.stringValue("status", "CONFIRMADO");
                }).build()).toPact();
    }

    @Test
    @PactTestFor(pactMethod = "umPedido")
    void pedido(MockServer servidor) {
        assertThat(bff(servidor).pedido(PEDIDO, TOKEN).path("lojaId").asInt()).isEqualTo(12);
    }

    @Pact(provider = "pedidos", consumer = BFF)
    RequestResponsePact cancelamento(PactDslWithProvider pacto) {
        return pacto.given("a Juliana tem um pedido confirmado").uponReceiving("o cancelamento pela cliente")
                .method("POST").path("/pedidos/" + PEDIDO + "/cancelamento")
                .matchHeader("Authorization", "Bearer .+", "Bearer " + TOKEN)
                .willRespondWith().status(202).toPact();
    }

    @Test
    @PactTestFor(pactMethod = "cancelamento")
    void cancelar(MockServer servidor) {
        bff(servidor).cancelar(PEDIDO, TOKEN);
    }

    private static Servicos bff(MockServer servidor) {
        String url = servidor.getUrl();
        return new Servicos(new EnderecosProperties(url, url, url, url, url, Duration.ofSeconds(5), Duration.ofSeconds(5)));
    }
}
