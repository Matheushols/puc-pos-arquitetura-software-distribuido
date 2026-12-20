package br.pucminas.balcao.pedidos;

import br.pucminas.balcao.pedidos.eventos.OuvintesDaSaga;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PedidosIT extends Infra {

    private static final WireMockServer ESTOQUE = new WireMockServer(options().dynamicPort());
    private static final String ARTERIS = "7891000100103";
    private static final UUID JULIANA = UUID.randomUUID();

    @Autowired
    OuvintesDaSaga saga;
    @Autowired
    ObjectMapper json;

    @DynamicPropertySource
    static void estoque(DynamicPropertyRegistry registro) {
        ESTOQUE.start();
        registro.add("balcao.estoque-url", ESTOQUE::baseUrl);
    }

    @BeforeEach
    void lojaComCinco() {
        ESTOQUE.stubFor(com.github.tomakehurst.wiremock.client.WireMock.get(anyUrl()).willReturn(okJson("""
                {"consulteALoja":false,"lojas":[{"lojaId":12,"nome":"Aldeota","distanciaKm":0.0,"disponivel":5},
                                                {"lojaId":14,"nome":"Meireles","distanciaKm":2.4,"disponivel":9}]}""")));
    }

    @Test
    void criaOPedidoEPublicaOEventoNaMesmaTransacao() throws Exception {
        UUID id = criar("RECEITA_SIMPLES", 1);
        assertThat(publicados(id)).containsExactly("PedidoCriado");
        assertThat(dadosPublicados(id, "PedidoCriado")).contains("\"clienteRef\": \"cifrado\"", "\"total\": 89.90")
                .doesNotContain(JULIANA.toString());
    }

    @Test
    void mesmaChaveDeIdempotenciaDevolveOMesmoPedido() throws Exception {
        String corpo = corpo("LIVRE", 1);
        String chave = UUID.randomUUID().toString();
        String primeiro = id(enviar(corpo, chave));
        assertThat(id(enviar(corpo, chave))).isEqualTo(primeiro);
    }

    @Test
    void t06ControleEspecialDevolve422() throws Exception {
        enviar(corpo("CONTROLE_ESPECIAL", 1), null).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.type").value("/problemas/venda-somente-no-balcao"));
    }

    @Test
    void semDisponivelDevolve409ComAsLojasProximas() throws Exception {
        enviar(corpo("LIVRE", 6), null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.lojasProximas[1].nome").value("Meireles"));
    }

    @Test
    void comOEstoqueForaOPedidoSegue() throws Exception {
        ESTOQUE.stubFor(com.github.tomakehurst.wiremock.client.WireMock.get(anyUrl()).willReturn(serverError()));
        enviar(corpo("LIVRE", 6), null).andExpect(status().isAccepted());
    }

    @Test
    void caminhoFelizAteConcluido() throws Exception {
        UUID id = criar("RECEITA_SIMPLES", 1);
        receber(id, "EstoqueReservado", "{}");
        receber(id, "PagamentoPreAutorizado", "{}");
        receber(id, "PedidoEmSeparacao", "{\"prazo\":\"2027-03-15T14:03:14Z\"}");
        receber(id, "PedidoProntoParaRetirada", "{}");
        ver(id, JULIANA).andExpect(jsonPath("$.status").value("PRONTO"))
                .andExpect(jsonPath("$.prazoPronto").value("2027-03-15T14:03:14Z"))
                .andExpect(jsonPath("$.avisos.length()").value(2));
        receber(id, "PedidoRetirado", "{\"itensSemReceita\":[]}");
        receber(id, "PagamentoCapturado", "{\"valor\":58.44,\"descontoPendente\":false}");
        ver(id, JULIANA).andExpect(jsonPath("$.status").value("CONCLUIDO"))
                .andExpect(jsonPath("$.valorFinal").value(58.44))
                .andExpect(jsonPath("$.descontoPendente").value(false));
    }

    @Test
    void eventosForaDeOrdemEntreTopicosNaoVoltamOPedido() throws Exception {
        UUID id = criar("LIVRE", 1);
        receber(id, "PagamentoPreAutorizado", "{}");
        receber(id, "EstoqueReservado", "{}");
        ver(id, JULIANA).andExpect(jsonPath("$.status").value("CONFIRMADO"));
        receber(id, "PagamentoCapturado", "{\"valor\":89.90,\"descontoPendente\":false}");
        receber(id, "PedidoRetirado", "{\"itensSemReceita\":[]}");
        ver(id, JULIANA).andExpect(jsonPath("$.status").value("CONCLUIDO"));
    }

    @Test
    void t07AntimicrobianoAguardaAReceita() throws Exception {
        UUID id = criar("ANTIMICROBIANO", 1);
        assertThat(dadosPublicados(id, "PedidoCriado")).contains("\"pagoNaRetirada\": true");
        receber(id, "EstoqueReservado", "{}");
        receber(id, "PagamentoNaRetirada", "{}");
        ver(id, JULIANA).andExpect(jsonPath("$.status").value("AGUARDANDO_RECEITA"));
    }

    @Test
    void t14ItemSemProdutoSaiDoPedidoEDoTotal() throws Exception {
        UUID id = criar("LIVRE", 2);
        receber(id, "PagamentoPreAutorizado", "{}");
        receber(id, "ItemSemProduto", "{\"sku\":\"%s\"}".formatted(ARTERIS));
        ver(id, JULIANA).andExpect(jsonPath("$.itens.length()").value(0)).andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void t16MesmoEventoDuasVezesGeraUmAviso() throws Exception {
        UUID id = criar("LIVRE", 1);
        String mensagem = evento("PagamentoRecusado", id, "{}");
        saga.receber(mensagem);
        saga.receber(mensagem);
        ver(id, JULIANA).andExpect(jsonPath("$.status").value("CANCELADO"))
                .andExpect(jsonPath("$.avisos.length()").value(1));
    }

    @Test
    void soADonaEALojaDoPedidoVeem() throws Exception {
        UUID id = criar("LIVRE", 1);
        ver(id, UUID.randomUUID()).andExpect(status().isNotFound());
        http.perform(get("/pedidos/" + id).with(daLoja(12))).andExpect(status().isOk());
        http.perform(get("/pedidos/" + id).with(daLoja(14))).andExpect(status().isNotFound());
        http.perform(get("/pedidos/" + id)).andExpect(status().isUnauthorized());
    }

    @Test
    void cancelamentoEPedidoALoja() throws Exception {
        UUID id = criar("LIVRE", 1);
        cancelar(id).andExpect(status().isConflict());
        receber(id, "PagamentoPreAutorizado", "{}");
        cancelar(id).andExpect(status().isAccepted());
        assertThat(publicados(id)).containsExactly("PedidoCriado", "CancelamentoSolicitado");
        ver(id, JULIANA).andExpect(jsonPath("$.status").value("CONFIRMADO"));
        receber(id, "PedidoCancelado", "{\"motivo\":\"a seu pedido\"}");
        ver(id, JULIANA).andExpect(jsonPath("$.status").value("CANCELADO"));
    }

    private ResultActions cancelar(UUID id) throws Exception {
        return http.perform(post("/pedidos/" + id + "/cancelamento").with(cliente(JULIANA)));
    }

    private ResultActions ver(UUID id, UUID cliente) throws Exception {
        return http.perform(get("/pedidos/" + id).with(cliente(cliente)));
    }

    private void receber(UUID pedido, String tipo, String dados) {
        saga.receber(evento(tipo, pedido, dados));
    }

    private UUID criar(String classe, int quantidade) throws Exception {
        return UUID.fromString(id(enviar(corpo(classe, quantidade), null).andExpect(status().isAccepted())));
    }

    private ResultActions enviar(String corpo, String chave) throws Exception {
        var pedido = post("/pedidos").with(cliente(JULIANA)).contentType(MediaType.APPLICATION_JSON).content(corpo);
        return http.perform(chave == null ? pedido : pedido.header("Idempotency-Key", chave));
    }

    private String id(ResultActions resposta) throws Exception {
        return json.readTree(resposta.andReturn().getResponse().getContentAsString()).get("id").asText();
    }

    private static String corpo(String classe, int quantidade) {
        return """
                {"lojaId":12,"cartao":"tok_ok","descontoPendente":true,"itens":[{"sku":"%s","nome":"Arteris 50 mg",
                 "quantidade":%d,"precoUnitario":89.90,"percentualDesconto":0,"classe":"%s"}]}"""
                .formatted(ARTERIS, quantidade, classe);
    }

    private static RequestPostProcessor cliente(UUID id) {
        return jwt().jwt(token -> token.subject(id.toString()).claim("nome", "Juliana Nogueira")
                .claim("papel", "CLIENTE").claim("cpf_ref", "cifrado"));
    }

    private static RequestPostProcessor daLoja(int loja) {
        return jwt().jwt(token -> token.subject(UUID.randomUUID().toString()).claim("papel", "BALCONISTA")
                .claim("loja_id", loja));
    }
}
