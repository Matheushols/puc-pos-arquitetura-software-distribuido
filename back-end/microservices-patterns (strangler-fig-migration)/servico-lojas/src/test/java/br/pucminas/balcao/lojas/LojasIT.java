package br.pucminas.balcao.lojas;

import br.pucminas.balcao.lojas.eventos.OuvintesDaSaga;
import br.pucminas.balcao.lojas.separacao.FilaDeSeparacao;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LojasIT extends Infra {

    private static final WireMockServer PAGAMENTOS = new WireMockServer(options().dynamicPort());
    private static final String ARTERIS = "7891000100103";
    private static final String PROTETOR = "7891000100202";
    private static final String COM_RECEITA = "\"receitasConferidas\":[\"" + ARTERIS + "\"]";

    @Autowired
    OuvintesDaSaga saga;
    @Autowired
    FilaDeSeparacao fila;

    private UUID pedido;

    @DynamicPropertySource
    static void pagamentos(DynamicPropertyRegistry registro) {
        PAGAMENTOS.start();
        registro.add("balcao.pagamentos-url", PAGAMENTOS::baseUrl);
    }

    @BeforeEach
    void pedidoNovo() {
        pedido = UUID.randomUUID();
        previa("108.34", false);
    }

    @Test
    void oPedidoPagoEntraNaFilaComPrazoDeUmaHora() throws Exception {
        pagar(false, "RECEITA_SIMPLES", false);
        http.perform(get("/api/lojas/12/separacoes").with(farmaceutica()))
                .andExpect(jsonPath("$[?(@.pedidoId == '%s')].prazo".formatted(pedido)).value("2027-03-15T14:03:14Z"))
                .andExpect(jsonPath("$[0].codigoRetirada").doesNotExist());
        assertThat(publicados(pedido)).containsExactly("PedidoEmSeparacao");
    }

    @Test
    void pagamentoQueChegaAntesDoPedidoETentadoDeNovo() {
        String pago = evento("PagamentoPreAutorizado", pedido, "{}");
        assertThatThrownBy(() -> saga.receber(pago)).isInstanceOf(IllegalStateException.class);
        receber("PedidoCriado", pedidoCriado(false, "LIVRE", false));
        saga.receber(pago);
        assertThat(situacao()).isEqualTo("A_SEPARAR");
    }

    @Test
    void retiradaDaJulianaComDescontoQueVoltou() throws Exception {
        pronto(true, "RECEITA_SIMPLES", false);
        http.perform(get("/api/lojas/12/separacoes/" + pedido + "/previa").param("receitas", ARTERIS).with(farmaceutica()))
                .andExpect(jsonPath("$.valor").value(108.34)).andExpect(jsonPath("$.aviso").isEmpty());
        retirar(COM_RECEITA, farmaceutica()).andExpect(status().isNoContent());
        assertThat(publicados(pedido)).containsExactly("PedidoEmSeparacao", "PedidoProntoParaRetirada", "PedidoRetirado");
        assertThat(jdbc.queryForObject("SELECT farmaceutico_crf FROM separacao WHERE pedido_id = ?", String.class, pedido))
                .isEqualTo("CRF-CE 4821");
        retirar(COM_RECEITA, farmaceutica()).andExpect(status().isConflict());
    }

    @Test
    void t12ComOPbmForaAClienteEAvisadaAntes() throws Exception {
        previa("139.80", true);
        pronto(true, "RECEITA_SIMPLES", false);
        retirar(COM_RECEITA, farmaceutica()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("/problemas/desconto-ainda-pendente"))
                .andExpect(jsonPath("$.valor").value(139.80));
        retirar(COM_RECEITA + ",\"aceitaValorCheio\":true", farmaceutica()).andExpect(status().isNoContent());
        assertThat(dadosPublicados(pedido, "PedidoRetirado")).contains("\"descontoPendente\": true");
    }

    @Test
    void semAReceitaOItemFicaNaLoja() throws Exception {
        pronto(false, "RECEITA_SIMPLES", false);
        retirar("\"receitasConferidas\":[]", balconista()).andExpect(status().isNoContent());
        assertThat(dadosPublicados(pedido, "PedidoRetirado"))
                .contains("\"itensSemReceita\": [\"" + ARTERIS + "\"]", "\"sku\": \"" + PROTETOR + "\"");
    }

    @Test
    void aReceitaEConferidaPeloFarmaceutico() throws Exception {
        pronto(false, "RECEITA_SIMPLES", false);
        retirar(COM_RECEITA, balconista()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("/problemas/farmaceutico-obrigatorio"));
    }

    @Test
    void t07AntimicrobianoSoSaiPagoNoCaixaComReceitaRetida() throws Exception {
        pronto(false, "ANTIMICROBIANO", true);
        retirar(COM_RECEITA, farmaceutica()).andExpect(jsonPath("$.type").value("/problemas/pagamento-no-caixa"));
        retirar(COM_RECEITA + ",\"comprovantePdv\":\"PDV-12-991\"", farmaceutica()).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("SELECT receita_retida FROM separacao WHERE pedido_id = ?", Boolean.class, pedido))
                .isTrue();
    }

    @Test
    void soQuemEstaNoPedidoRetira() throws Exception {
        pronto(false, "LIVRE", false);
        retirar("K7M-42", "Outra Pessoa", "", balconista())
                .andExpect(jsonPath("$.type").value("/problemas/pessoa-nao-autorizada"));
        retirar("A2A-22", "Juliana Nogueira", "", balconista())
                .andExpect(jsonPath("$.type").value("/problemas/codigo-invalido"));
        retirar("k7m-42", "JOAO NOGUEIRA", "", balconista()).andExpect(status().isNoContent());
    }

    @Test
    void t14ItemSemProdutoSaiESemNenhumOPedidoECancelado() throws Exception {
        pagar(false, "LIVRE", false);
        falta(ARTERIS).andExpect(jsonPath("$.itens.length()").value(1));
        falta(PROTETOR).andExpect(jsonPath("$.status").value("CANCELADA"));
        assertThat(publicados(pedido))
                .containsExactly("PedidoEmSeparacao", "ItemSemProduto", "ItemSemProduto", "PedidoCancelado");
    }

    @Test
    void t15TresDiasSemRetirada() throws Exception {
        pronto(false, "LIVRE", false);
        fila.expirarProntasAntesDe(Instant.now().minus(Duration.ofDays(3)));
        assertThat(situacao()).isEqualTo("PRONTA");
        jdbc.update("UPDATE separacao SET pronta_em = pronta_em - interval '3 days 1 second' WHERE pedido_id = ?", pedido);
        fila.expirarProntasAntesDe(Instant.now().minus(Duration.ofDays(3)));
        assertThat(situacao()).isEqualTo("EXPIRADA");
        assertThat(publicados(pedido)).endsWith("PedidoExpirado");
    }

    @Test
    void cancelamentoDepoisDaRetiradaEIgnorado() throws Exception {
        pronto(false, "LIVRE", false);
        retirar("\"receitasConferidas\":[]", balconista()).andExpect(status().isNoContent());
        receber("CancelamentoSolicitado", "{}");
        assertThat(situacao()).isEqualTo("RETIRADA");
        assertThat(publicados(pedido)).doesNotContain("PedidoCancelado");
    }

    @Test
    void reservaEmRiscoVaiParaOComecoDaFila() throws Exception {
        pagar(false, "LIVRE", false);
        receber("ReservaEmRisco", "{\"sku\":\"%s\"}".formatted(ARTERIS));
        http.perform(get("/api/lojas/12/separacoes").with(balconista()))
                .andExpect(jsonPath("$[0].pedidoId").value(pedido.toString()));
        falta(ARTERIS);
        falta(PROTETOR);
    }

    @Test
    void umaLojaNaoMexeNoPedidoDaOutra() throws Exception {
        pronto(false, "LIVRE", false);
        http.perform(get("/api/lojas/12/separacoes").with(atendente(14, "FARMACEUTICO", "CRF"))).andExpect(status().isForbidden());
        http.perform(post("/api/lojas/14/separacoes/" + pedido + "/devolucao").with(atendente(14, "BALCONISTA", null)))
                .andExpect(status().isNotFound());
        http.perform(get("/api/lojas/12/separacoes")).andExpect(status().isUnauthorized());
        http.perform(get("/api/lojas")).andExpect(jsonPath("$.length()").value(7));
    }

    private void pagar(boolean descontoPendente, String classe, boolean pagoNaRetirada) {
        receber("PedidoCriado", pedidoCriado(descontoPendente, classe, pagoNaRetirada));
        receber(pagoNaRetirada ? "PagamentoNaRetirada" : "PagamentoPreAutorizado", "{}");
    }

    private void pronto(boolean descontoPendente, String classe, boolean pagoNaRetirada) throws Exception {
        pagar(descontoPendente, classe, pagoNaRetirada);
        http.perform(post("/api/lojas/12/separacoes/" + pedido + "/pronta").with(balconista())).andExpect(status().isOk());
    }

    private ResultActions falta(String sku) throws Exception {
        return http.perform(post("/api/lojas/12/separacoes/" + pedido + "/itens/" + sku + "/falta").with(balconista()));
    }

    private ResultActions retirar(String resto, RequestPostProcessor quem) throws Exception {
        return retirar("K7M-42", "Juliana Nogueira", "," + resto, quem);
    }

    private ResultActions retirar(String codigo, String nome, String resto, RequestPostProcessor quem) throws Exception {
        return http.perform(post("/api/lojas/12/separacoes/" + pedido + "/retirada").with(quem)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"codigo\":\"%s\",\"nomeNoDocumento\":\"%s\"%s}".formatted(codigo, nome, resto)));
    }

    private void receber(String tipo, String dados) {
        saga.receber(evento(tipo, pedido, dados));
    }

    private static void previa(String valor, boolean pendente) {
        PAGAMENTOS.stubFor(com.github.tomakehurst.wiremock.client.WireMock.get(anyUrl())
                .willReturn(okJson("{\"valor\":%s,\"descontoPendente\":%s}".formatted(valor, pendente))));
    }

    private static String pedidoCriado(boolean descontoPendente, String classe, boolean pagoNaRetirada) {
        return """
                {"codigoRetirada":"K7M-42","lojaId":12,"clienteNome":"Juliana Nogueira","autorizado":"João Nogueira",
                 "descontoPendente":%s,"pagoNaRetirada":%s,"itens":[
                 {"sku":"%s","nome":"Arteris 50 mg","quantidade":1,"precoUnitario":89.90,"desconto":0,"classe":"%s"},
                 {"sku":"%s","nome":"Protetor solar","quantidade":1,"precoUnitario":49.90,"desconto":0,"classe":"LIVRE"}]}"""
                .formatted(descontoPendente, pagoNaRetirada, ARTERIS, classe, PROTETOR);
    }

    private static RequestPostProcessor farmaceutica() {
        return atendente(12, "FARMACEUTICO", "CRF-CE 4821");
    }

    private static RequestPostProcessor balconista() {
        return atendente(12, "BALCONISTA", null);
    }

    private static RequestPostProcessor atendente(int loja, String papel, String crf) {
        return jwt().jwt(token -> {
            token.claim("loja_id", loja).claim("papel", papel);
            if (crf != null) {
                token.claim("crf", crf);
            }
        }).authorities(new SimpleGrantedAuthority("ROLE_" + papel));
    }

    private String situacao() {
        return jdbc.queryForObject("SELECT status FROM separacao WHERE pedido_id = ?", String.class, pedido);
    }
}
