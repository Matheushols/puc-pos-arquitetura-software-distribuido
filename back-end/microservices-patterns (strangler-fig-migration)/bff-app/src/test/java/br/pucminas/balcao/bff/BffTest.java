package br.pucminas.balcao.bff;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class BffTest {

    private static final WireMockServer SERVICOS = new WireMockServer(options().dynamicPort());
    private static final String ARTERIS = "7891000100103";

    @Autowired
    MockMvc http;

    @DynamicPropertySource
    static void enderecos(DynamicPropertyRegistry registro) {
        SERVICOS.start();
        for (String servico : new String[] {"catalogo", "estoque", "pedidos", "descontos", "lojas"}) {
            registro.add("balcao." + servico + "-url", SERVICOS::baseUrl);
        }
    }

    @BeforeEach
    void tudoNoAr() {
        SERVICOS.resetAll();
        quando("/api/produtos", okJson("""
                [{"sku":"7891000100103","nome":"Arteris 50 mg","classe":"RECEITA_SIMPLES","preco":89.90,
                  "vendivelPeloApp":true,"exigeReceita":true,"marca":"Arteris"}]"""));
        quando("/api/disponibilidade/.*", okJson("{\"lojas\":[{\"lojaId\":12,\"disponivel\":5}]}"));
        quando("/descontos", okJson("{\"descontoPendente\":false,\"descontos\":[{\"sku\":\"7891000100103\",\"percentual\":35}]}"));
        quando("/api/lojas", okJson("[{\"id\":12,\"nome\":\"Balcão Aldeota\",\"cidadeUf\":\"Fortaleza/CE\"}]"));
        quando("/pedidos", okJson("[{\"id\":\"p1\",\"lojaId\":12,\"status\":\"PRONTO\"},{\"id\":\"p2\",\"lojaId\":99}]"));
        SERVICOS.stubFor(com.github.tomakehurst.wiremock.client.WireMock.post("/pedidos")
                .willReturn(okJson("{\"id\":\"p1\",\"codigoRetirada\":\"K7M-42\",\"status\":\"CRIADO\"}").withStatus(202)));
    }

    @Test
    void telaDoProdutoJuntaTresServicos() throws Exception {
        tela().andExpect(jsonPath("$.produto.nome").value("Arteris 50 mg"))
                .andExpect(jsonPath("$.disponibilidade.lojas[0].disponivel").value(5))
                .andExpect(jsonPath("$.percentualDesconto").value(35))
                .andExpect(jsonPath("$.indisponivel").isEmpty())
                .andExpect(header().string("X-Caminho", "novo"));
    }

    @Test
    void parteLentaOuForaDoArNaoDerrubaATela() throws Exception {
        quando("/api/produtos", serverError());
        quando("/descontos", okJson("{}").withFixedDelay(1_500));
        tela().andExpect(status().isOk())
                .andExpect(jsonPath("$.disponibilidade.lojas[0].disponivel").value(5))
                .andExpect(jsonPath("$.indisponivel", contains("produto", "desconto")));
    }

    @Test
    void oPrecoDoPedidoVemDoCatalogo() throws Exception {
        comprar().andExpect(status().isAccepted()).andExpect(jsonPath("$.codigoRetirada").value("K7M-42"))
                .andExpect(jsonPath("$.mensagem").doesNotExist());
        SERVICOS.verify(postRequestedFor(urlEqualTo("/pedidos"))
                .withHeader("Idempotency-Key", equalTo("chave-1"))
                .withRequestBody(matchingJsonPath("$.itens[0].precoUnitario", equalTo("89.9")))
                .withRequestBody(matchingJsonPath("$.itens[0].percentualDesconto", equalTo("35")))
                .withRequestBody(matchingJsonPath("$.descontoPendente", equalTo("false"))));
    }

    @Test
    void semRespostaDosDescontosOPedidoSegueComOAviso() throws Exception {
        quando("/descontos", aResponse().withFixedDelay(1_500));
        comprar().andExpect(status().isAccepted())
                .andExpect(jsonPath("$.mensagem").value(containsString("Você só paga o valor final")));
        SERVICOS.verify(postRequestedFor(urlEqualTo("/pedidos"))
                .withRequestBody(matchingJsonPath("$.descontoPendente", equalTo("true"))));
    }

    @Test
    void aRecusaDoPedidoChegaAoAppComoVeio() throws Exception {
        SERVICOS.stubFor(com.github.tomakehurst.wiremock.client.WireMock.post("/pedidos").willReturn(aResponse().withStatus(409)
                .withHeader("Content-Type", "application/problem+json")
                .withBody("{\"type\":\"/problemas/sem-disponivel-na-loja\"}")));
        comprar().andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("/problemas/sem-disponivel-na-loja"));
    }

    @Test
    void semCatalogoNaoHaPreco() throws Exception {
        quando("/api/produtos", serverError());
        comprar().andExpect(status().isServiceUnavailable()).andExpect(header().string("Retry-After", "5"));
    }

    @Test
    void meusPedidosComONomeDaLoja() throws Exception {
        http.perform(get("/api/app/pedidos").with(juliana()))
                .andExpect(jsonPath("$[0].loja.nome").value("Balcão Aldeota"))
                .andExpect(jsonPath("$[1].indisponivel", contains("loja")));
    }

    @Test
    void semTokenNaoEntra() throws Exception {
        http.perform(get("/api/app/pedidos")).andExpect(status().isUnauthorized());
    }

    private ResultActions tela() throws Exception {
        return http.perform(get("/api/app/produtos/" + ARTERIS).param("lat", "-3.7372").param("lon", "-38.5020").with(juliana()));
    }

    private ResultActions comprar() throws Exception {
        return http.perform(post("/api/app/pedidos").with(juliana()).contentType(MediaType.APPLICATION_JSON)
                .header("Idempotency-Key", "chave-1")
                .content("{\"lojaId\":12,\"cartao\":\"tok_ok\",\"itens\":[{\"sku\":\"%s\",\"quantidade\":1}]}".formatted(ARTERIS)));
    }

    private static void quando(String caminho, ResponseDefinitionBuilder resposta) {
        SERVICOS.stubFor(com.github.tomakehurst.wiremock.client.WireMock.get(urlPathMatching(caminho)).willReturn(resposta));
    }

    private static RequestPostProcessor juliana() {
        return jwt().jwt(token -> token.claim("cpf_ref", "cifrado").claim("papel", "CLIENTE"));
    }
}
