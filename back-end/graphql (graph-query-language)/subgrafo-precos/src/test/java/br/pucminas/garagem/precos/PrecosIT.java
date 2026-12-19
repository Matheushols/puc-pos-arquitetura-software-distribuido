package br.pucminas.garagem.precos;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlMatching;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.graphql.tester.AutoConfigureHttpGraphQlTester;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.graphql.test.tester.HttpGraphQlTester;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;

import br.pucminas.garagem.plataforma.teste.Pedidos;
import br.pucminas.garagem.plataforma.teste.RedisDeTeste;

@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureHttpGraphQlTester
class PrecosIT {

    @RegisterExtension
    static final WireMockExtension EXTERNOS = WireMockExtension.newInstance()
            .options(WireMockConfiguration.options().dynamicPort()).build();

    @Autowired
    private HttpGraphQlTester gateway;
    @Autowired
    private StringRedisTemplate redis;

    @DynamicPropertySource
    static void infraestrutura(DynamicPropertyRegistry propriedades) {
        RedisDeTeste.registrar(propriedades);
        propriedades.add("garagem.fipe.url", EXTERNOS::baseUrl);
        propriedades.add("garagem.banco.url", EXTERNOS::baseUrl);
    }

    @BeforeEach
    void externosRespondendo() {
        redis.delete(redis.keys("garagem:fipe:*"));
        EXTERNOS.stubFor(get(urlMatching("/v1/referencias/.*"))
                .willReturn(okJson("{\"valor\": 71200.00, \"mesReferencia\": \"03/2027\"}")));
        EXTERNOS.stubFor(get(urlPathEqualTo("/v1/taxas")).willReturn(okJson("{\"taxaMensal\": 1.79}")));
    }

    /** The composition reads this: the definitions the library adds would be refused as duplicates. */
    @Test
    void servicoDevolveOEsquemaEscritoNoRepositorio() {
        assertThat(gateway.document("{ _service { sdl } }").execute().path("_service.sdl").entity(String.class).get())
                .contains("@requires(fields: \"codigoFipe preco ano\")").doesNotContain("federation__");
    }

    @Test
    void seloDoExemplo() {
        GraphQlTester.Response resposta = precos(List.of(anuncio("an_7Hq2", "015157-9", "68900.00")),
                "precoReferencia { valor mesReferencia diferencaPercentual abaixoDaFipe }");
        resposta.path("_entities[0].precoReferencia").matchesJson("""
                {"valor": "71200.00", "mesReferencia": "03/2027", "diferencaPercentual": 3.23, "abaixoDaFipe": true}""");
    }

    /** Section 18.2: 20 ads of 14 models with 11 in the cache become one MGET and 3 external calls. */
    @Test
    void soOsModelosQueFaltamVaoATabela() {
        precos(IntStream.range(0, 11).mapToObj(this::anuncio).toList(), "precoReferencia { valor }");
        EXTERNOS.resetRequests();

        GraphQlTester.Response resposta = precos(IntStream.range(0, 20).mapToObj(n -> anuncio(n % 14)).toList(),
                "precoReferencia { valor }");
        assertThat(resposta.path("_entities[*].precoReferencia.valor").entityList(String.class).get()).hasSize(20);
        EXTERNOS.verify(3, getRequestedFor(urlMatching("/v1/referencias/.*")));

        EXTERNOS.resetRequests();
        precos(IntStream.range(0, 14).mapToObj(this::anuncio).toList(), "precoReferencia { valor }");
        EXTERNOS.verify(0, getRequestedFor(anyUrl()));
    }

    /** RN06. */
    @Test
    void cacheValePorVinteEQuatroHoras() {
        precos(List.of(anuncio(1)), "precoReferencia { valor }");
        Set<String> chaves = redis.keys("garagem:fipe:*");
        assertThat(chaves).singleElement().satisfies(chave ->
                assertThat(redis.getExpire(chave)).isBetween(86_300L, 86_400L));
    }

    @Test
    void modeloForaDaTabelaVemNuloSemErro() {
        EXTERNOS.stubFor(get(urlMatching("/v1/referencias/.*")).willReturn(aResponse().withStatus(404)));
        precos(List.of(anuncio(1)), "precoReferencia { valor }").path("_entities[0].precoReferencia").valueIsNull();
    }

    @Test
    void umaFalhaDaTabelaNaoDerrubaOsOutrosAnuncios() {
        EXTERNOS.stubFor(get(urlMatching("/v1/referencias/000002-0/.*")).willReturn(aResponse().withStatus(503)));
        precos(List.of(anuncio(1), anuncio(2)), "precoReferencia { valor }").errors()
                .satisfy(erros -> assertThat(erros).singleElement().satisfies(erro -> {
                    assertThat(erro.getPath()).isEqualTo("_entities[1].precoReferencia");
                    assertThat(erro.getExtensions()).containsEntry("code", "SERVICO_EXTERNO_INDISPONIVEL");
                }))
                .path("_entities[0].precoReferencia.valor").entity(String.class).isEqualTo("71200.00");
    }

    /** T05 end to end, with a single call to the bank for the whole batch. */
    @Test
    void simulacaoDoExemplo() {
        EXTERNOS.resetRequests();
        GraphQlTester.Response resposta = precos(
                List.of(anuncio("an_7Hq2", "015157-9", "68900.00"), anuncio("an_7Hq3", "015157-9", "66900.00")),
                "simularFinanciamento(entrada: \"20000.00\", parcelas: 48) { valorParcela taxaMensal totalPago }");
        resposta.path("_entities[0].simularFinanciamento").matchesJson(
                "{\"valorParcela\": \"1526.88\", \"taxaMensal\": 1.79, \"totalPago\": \"73290.03\"}");
        resposta.path("_entities[1].simularFinanciamento.valorParcela").entity(String.class).isEqualTo("1464.43");
        EXTERNOS.verify(1, getRequestedFor(urlPathEqualTo("/v1/taxas")));
    }

    /** T06. */
    @Test
    void entradaDeDezPorCentoERecusadaSemChamarOBanco() {
        EXTERNOS.resetRequests();
        precos(List.of(anuncio("an_7Hq2", "015157-9", "68900.00")),
                "simularFinanciamento(entrada: \"6890.00\", parcelas: 48) { valorParcela }").errors()
                .satisfy(erros -> assertThat(erros).singleElement().satisfies(erro ->
                        assertThat(erro.getExtensions()).containsEntry("code", "SIMULACAO_INVALIDA")));
        EXTERNOS.verify(0, getRequestedFor(anyUrl()));
    }

    private GraphQlTester.Response precos(List<Map<String, Object>> representacoes, String campos) {
        return Pedidos.entidades(gateway, "Anuncio", campos, representacoes);
    }

    private Map<String, Object> anuncio(int modelo) {
        return anuncio("an_" + modelo, "%06d-0".formatted(modelo), "68900.00");
    }

    private static Map<String, Object> anuncio(String id, String codigoFipe, String preco) {
        Map<String, Object> representacao = new HashMap<>(Pedidos.representacao("Anuncio", id));
        representacao.putAll(Map.of("codigoFipe", codigoFipe, "preco", preco, "ano", 2022));
        return representacao;
    }
}
