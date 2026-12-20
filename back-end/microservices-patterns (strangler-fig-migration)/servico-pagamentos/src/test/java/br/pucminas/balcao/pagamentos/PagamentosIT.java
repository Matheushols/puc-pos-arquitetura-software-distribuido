package br.pucminas.balcao.pagamentos;

import br.pucminas.balcao.pagamentos.eventos.OuvintesDaSaga;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.ok;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.status;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

class PagamentosIT extends Infra {

    private static final WireMockServer EXTERNOS = new WireMockServer(options().dynamicPort());
    private static final String ARTERIS = "7891000100103";
    private static final String PROTETOR = "7891000100202";
    private static final String TUDO = "{\"itensRetirados\":[{\"sku\":\"%s\"},{\"sku\":\"%s\"}]}".formatted(ARTERIS, PROTETOR);

    @Autowired
    OuvintesDaSaga saga;

    private UUID pedido;
    private String transacao;

    @DynamicPropertySource
    static void externos(DynamicPropertyRegistry registro) {
        EXTERNOS.start();
        registro.add("balcao.gateway-pagamento-url", EXTERNOS::baseUrl);
        registro.add("balcao.descontos-url", EXTERNOS::baseUrl);
    }

    @BeforeEach
    void externosNoAr() {
        pedido = UUID.randomUUID();
        transacao = "tx_" + pedido;
        EXTERNOS.resetAll();
        EXTERNOS.stubFor(post("/pre-autorizacoes").willReturn(okJson("{\"id\":\"%s\"}".formatted(transacao))));
        EXTERNOS.stubFor(post(urlPathMatching("/pre-autorizacoes/.+/.+")).willReturn(ok()));
        descontos("{\"descontoPendente\":false,\"descontos\":[{\"sku\":\"%s\",\"percentual\":35,\"origem\":\"PBM\"}]}"
                .formatted(ARTERIS));
    }

    @Test
    void t11DescontoPendenteComOPbmDeVoltaCaptura10834() {
        autorizar(true, false);
        assertThat(dadosPublicados(pedido, "PagamentoPreAutorizado")).contains("\"valor\": 139.80");
        receber("PedidoRetirado", TUDO);
        EXTERNOS.verify(postRequestedFor(urlEqualTo("/pre-autorizacoes/" + transacao + "/captura"))
                .withRequestBody(matchingJsonPath("$.valor", equalTo("108.34"))));
        assertThat(dadosPublicados(pedido, "PagamentoCapturado"))
                .contains("\"valor\": 108.34", "\"liberado\": 31.46", "\"descontoPendente\": false");
    }

    @Test
    void t12PbmAindaForaCapturaOValorCheioComAvisoAntes() throws Exception {
        descontos("{\"descontoPendente\":true,\"descontos\":[]}");
        autorizar(true, false);
        previa().andExpect(jsonPath("$.valor").value(139.80)).andExpect(jsonPath("$.descontoPendente").value(true));
        receber("PedidoRetirado", TUDO);
        assertThat(dadosPublicados(pedido, "PagamentoCapturado"))
                .contains("\"valor\": 139.80", "\"descontoPendente\": true");
    }

    @Test
    void oValorDaPreviaEOQueSeCobraMesmoSeOPbmCairDepois() throws Exception {
        autorizar(true, false);
        previa().andExpect(jsonPath("$.valor").value(108.34));
        descontos("{\"descontoPendente\":true,\"descontos\":[]}");
        receber("PedidoRetirado", TUDO);
        assertThat(dadosPublicados(pedido, "PagamentoCapturado")).contains("\"valor\": 108.34");
    }

    @Test
    void t13CartaoRecusado() {
        EXTERNOS.stubFor(post("/pre-autorizacoes").willReturn(status(402)));
        autorizar(false, false);
        assertThat(publicados(pedido)).containsExactly("PagamentoRecusado");
        assertThat(situacao()).isEqualTo("RECUSADO");
    }

    @Test
    void t14ItemSemProdutoAjustaAPreAutorizacao() {
        autorizar(false, false);
        receber("ItemSemProduto", "{\"sku\":\"%s\"}".formatted(PROTETOR));
        EXTERNOS.verify(postRequestedFor(urlEqualTo("/pre-autorizacoes/" + transacao + "/ajuste"))
                .withRequestBody(matchingJsonPath("$.valor", equalTo("89.9"))));
        receber("PedidoRetirado", "{\"itensRetirados\":[{\"sku\":\"%s\"}]}".formatted(ARTERIS));
        assertThat(dadosPublicados(pedido, "PagamentoCapturado")).contains("\"valor\": 89.90");
    }

    @Test
    void t15PedidoExpiradoCancelaAPreAutorizacao() {
        autorizar(false, false);
        receber("PedidoExpirado", "{}");
        EXTERNOS.verify(postRequestedFor(urlEqualTo("/pre-autorizacoes/" + transacao + "/cancelamento")));
        assertThat(situacao()).isEqualTo("CANCELADO");
        receber("PedidoRetirado", TUDO);
        assertThat(publicados(pedido)).containsExactly("PagamentoPreAutorizado", "PagamentoCancelado");
    }

    @Test
    void t16MesmaRetiradaDuasVezesCapturaUmaVez() {
        autorizar(false, false);
        String mensagem = evento("PedidoRetirado", pedido, TUDO);
        saga.receber(mensagem);
        saga.receber(mensagem);
        receber("PedidoRetirado", TUDO);
        EXTERNOS.verify(1, postRequestedFor(urlEqualTo("/pre-autorizacoes/" + transacao + "/captura"))
                .withHeader("Idempotency-Key", equalTo(pedido + ":captura")));
    }

    @Test
    void t07AntimicrobianoNaoPassaPeloCartao() {
        autorizar(false, true);
        assertThat(publicados(pedido)).containsExactly("PagamentoNaRetirada");
        receber("PedidoRetirado", "{\"itensRetirados\":[{\"sku\":\"%s\"}],\"comprovante\":\"PDV-12-991\"}".formatted(ARTERIS));
        assertThat(dadosPublicados(pedido, "PagamentoCapturado")).contains("PDV-12-991", "\"valor\": 89.90");
        EXTERNOS.verify(0, postRequestedFor(urlPathMatching("/pre-autorizacoes.*")));
    }

    @Test
    void itemSemReceitaNaoECobrado() {
        autorizar(false, false);
        receber("PedidoRetirado", "{\"itensRetirados\":[{\"sku\":\"%s\"}]}".formatted(PROTETOR));
        assertThat(dadosPublicados(pedido, "PagamentoCapturado")).contains("\"valor\": 49.90", "\"liberado\": 89.90");
    }

    @Test
    void devolucaoEstornaOCapturado() {
        autorizar(false, false);
        receber("PedidoRetirado", TUDO);
        receber("PedidoDevolvido", "{}");
        assertThat(dadosPublicados(pedido, "PagamentoEstornado")).contains("139.80");
        assertThat(situacao()).isEqualTo("ESTORNADO");
    }

    @Test
    void gatewayForaDoArNaoMarcaOEventoComoProcessado() {
        receber("PedidoCriado", pedidoCriado(false, false));
        EXTERNOS.stubFor(post("/pre-autorizacoes").willReturn(serverError()));
        String mensagem = evento("EstoqueReservado", pedido, "{}");
        assertThatThrownBy(() -> saga.receber(mensagem)).isInstanceOf(RestClientException.class);
        EXTERNOS.stubFor(post("/pre-autorizacoes").willReturn(okJson("{\"id\":\"%s\"}".formatted(transacao))));
        saga.receber(mensagem);
        assertThat(publicados(pedido)).containsExactly("PagamentoPreAutorizado");
    }

    @Test
    void reservaQueChegaAntesDoPedidoETentadaDeNovo() {
        String reservado = evento("EstoqueReservado", pedido, "{}");
        assertThatThrownBy(() -> saga.receber(reservado)).isInstanceOf(IllegalStateException.class);
        receber("PedidoCriado", pedidoCriado(false, false));
        saga.receber(reservado);
        assertThat(publicados(pedido)).containsExactly("PagamentoPreAutorizado");
    }

    private void autorizar(boolean descontoPendente, boolean pagoNaRetirada) {
        receber("PedidoCriado", pedidoCriado(descontoPendente, pagoNaRetirada));
        receber("EstoqueReservado", "{}");
    }

    private static String pedidoCriado(boolean descontoPendente, boolean pagoNaRetirada) {
        return """
                {"cartao":"tok_ok","clienteRef":"cifrado","descontoPendente":%s,"pagoNaRetirada":%s,"itens":[
                 {"sku":"%s","nome":"Arteris","quantidade":1,"precoUnitario":89.90,"desconto":0.00,"classe":"RECEITA_SIMPLES"},
                 {"sku":"%s","nome":"Protetor","quantidade":1,"precoUnitario":49.90,"desconto":0.00,"classe":"LIVRE"}]}"""
                .formatted(descontoPendente, pagoNaRetirada, ARTERIS, PROTETOR);
    }

    private ResultActions previa() throws Exception {
        return http.perform(get("/pagamentos/" + pedido + "/previa")
                .with(jwt().authorities(List.of(new SimpleGrantedAuthority("ROLE_FARMACEUTICO")))));
    }

    private void receber(String tipo, String dados) {
        saga.receber(evento(tipo, pedido, dados));
    }

    private static void descontos(String resposta) {
        EXTERNOS.stubFor(com.github.tomakehurst.wiremock.client.WireMock.get(urlPathEqualTo("/descontos"))
                .willReturn(okJson(resposta)));
    }

    private String situacao() {
        return jdbc.queryForObject("SELECT status FROM pagamento WHERE pedido_id = ?", String.class, pedido);
    }
}
