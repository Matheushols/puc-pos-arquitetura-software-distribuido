package br.pucminas.rango;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Instant;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The examples of section 12 and T24, against the sample data of section 18 and a real database. */
@SpringBootTest(properties = "spring.flyway.locations=classpath:db/migration,classpath:db/exemplo")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FluxoCompletoIntegracaoTest {

    private static final Instant VINTE_E_TRES_E_MEIA_EM_BH = Instant.parse("2026-12-03T02:30:00Z");
    private static final Instant VINTE_HORAS_EM_BH = Instant.parse("2026-12-03T23:00:00Z");

    private static final String PEDIDO_DA_ANA = """
            {"clienteId":1,"restauranteId":1,"enderecoId":1,
             "itens":[{"itemId":1,"quantidade":2,"observacao":"sem cebola"},{"itemId":3,"quantidade":1}],
             "cupom":"%s","pagamento":{"forma":"DINHEIRO","trocoPara":100.00}%s}""";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private RelogioAjustavel relogio;

    @TestConfiguration
    static class RelogioDeTeste {

        @Bean
        @Primary
        RelogioAjustavel relogioAjustavel() {
            return new RelogioAjustavel(VINTE_E_TRES_E_MEIA_EM_BH);
        }
    }

    @BeforeEach
    void voltarParaAsVinteETresEMeia() {
        relogio.ajustarPara(VINTE_E_TRES_E_MEIA_EM_BH);
    }

    @Test
    void fluxoCompletoDoPedidoAteAAvaliacao() throws Exception { // T24
        mvc.perform(get("/api/v1/restaurantes").param("enderecoId", "1").param("apenasAbertos", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].nome").value("Brasa Burger"))
                .andExpect(jsonPath("$.content[0].distanciaKm").value(6.33))
                .andExpect(jsonPath("$.content[0].taxaEntrega").value(10.20))
                .andExpect(jsonPath("$.content[0].aberto").value(true))
                .andExpect(jsonPath("$.content[0].notaMedia").value(4.7))
                .andExpect(jsonPath("$.content[1].nome").value("Cantina Pampulha"))
                .andExpect(jsonPath("$.content[1].distanciaKm").value(7.65))
                .andExpect(jsonPath("$.content[1].taxaEntrega").value(10.78))
                .andExpect(jsonPath("$.content[1].aberto").value(false));

        mvc.perform(json(post("/api/v1/pedidos/cotacao"), PEDIDO_DA_ANA.formatted("FRETEGRATIS", "")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtotal").value(86.30))
                .andExpect(jsonPath("$.taxaEntrega").value(10.20))
                .andExpect(jsonPath("$.desconto").value(10.20))
                .andExpect(jsonPath("$.total").value(86.30))
                .andExpect(jsonPath("$.avisos").isEmpty());

        String local = mvc.perform(json(post("/api/v1/pedidos"), PEDIDO_DA_ANA.formatted("BEMVINDO10", ",\"total\":1.00")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CRIADO"))
                .andExpect(jsonPath("$.enderecoEntrega")
                        .value("Av. Dom José Gaspar, 500 - Coração Eucarístico, Belo Horizonte"))
                .andExpect(jsonPath("$.distanciaKm").value(6.33))
                .andExpect(jsonPath("$.valores.subtotal").value(86.30))
                .andExpect(jsonPath("$.valores.taxaEntrega").value(10.20))
                .andExpect(jsonPath("$.valores.desconto").value(8.63))
                .andExpect(jsonPath("$.valores.total").value(87.87)) // T15: the "total" sent was ignored
                .andExpect(jsonPath("$.pagamento.troco").value(12.13))
                .andExpect(jsonPath("$.criadoEm").value("2026-12-03T02:30:00Z"))
                .andReturn().getResponse().getHeader("Location");
        String pedido = local.substring(local.indexOf("/api/v1/pedidos/"));

        for (String acao : new String[]{"confirmar", "iniciar-preparo", "despachar", "entregar"}) {
            mvc.perform(post(pedido + "/" + acao)).andExpect(status().isOk());
        }
        mvc.perform(json(post(pedido + "/avaliacao"), "{\"nota\":5,\"comentario\":\"Chegou quente!\"}"))
                .andExpect(status().isCreated());

        mvc.perform(get(pedido))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ENTREGUE"))
                .andExpect(jsonPath("$.historico", hasSize(5)))
                .andExpect(jsonPath("$.historico[4].de").value("SAIU_PARA_ENTREGA"))
                .andExpect(jsonPath("$.historico[4].para").value("ENTREGUE"))
                .andExpect(jsonPath("$.historico[4].ator").value("RESTAURANTE"));
        mvc.perform(get("/api/v1/cupons/BEMVINDO10")).andExpect(jsonPath("$.usosRealizados").value(1));
        mvc.perform(get("/api/v1/restaurantes/1")).andExpect(jsonPath("$.totalAvaliacoes").value(121));
        mvc.perform(json(post(pedido + "/avaliacao"), "{\"nota\":4}"))
                .andExpect(status().isUnprocessableEntity()); // T21
    }

    @Test
    void cancelarPedidoComCupomDevolveOUsoEDepoisDoPreparoNaoCancelaMais() throws Exception { // T18, 12.6
        String corpo = """
                {"clienteId":1,"restauranteId":1,"enderecoId":2,"itens":[{"itemId":2,"quantidade":1}],
                 "cupom":"DESCONTO5","pagamento":{"forma":"PIX"}}""";
        String primeiro = criar(corpo);
        mvc.perform(get("/api/v1/cupons/DESCONTO5")).andExpect(jsonPath("$.usosRealizados").value(1));

        mvc.perform(json(post(primeiro + "/cancelar"), "{\"motivo\":\"Pedi no endereço errado\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADO"))
                .andExpect(jsonPath("$.historico[1].ator").value("CLIENTE"));
        mvc.perform(get("/api/v1/cupons/DESCONTO5")).andExpect(jsonPath("$.usosRealizados").value(0));

        String segundo = criar(corpo); // the coupon can be used again after the refund
        mvc.perform(post(segundo + "/confirmar")).andExpect(status().isOk());
        mvc.perform(post(segundo + "/iniciar-preparo")).andExpect(status().isOk());
        mvc.perform(json(post(segundo + "/cancelar"), "{\"motivo\":\"Demorou demais\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value("/erros/transicao-invalida"))
                .andExpect(jsonPath("$.detail").value(
                        "Pedido %s está em EM_PREPARO e não pode ser cancelado.".formatted(id(segundo))));
    }

    @Test
    void enderecoForaDoRaioDoSushiKaze() throws Exception { // 12.5
        relogio.ajustarPara(VINTE_HORAS_EM_BH);

        mvc.perform(json(post("/api/v1/pedidos"), """
                        {"clienteId":1,"restauranteId":2,"enderecoId":1,"itens":[{"itemId":5,"quantidade":1}],
                         "pagamento":{"forma":"PIX"}}"""))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.type").value("/erros/fora-do-raio-de-entrega"))
                .andExpect(jsonPath("$.detail").value("O restaurante Sushi Kaze entrega até 5,0 km e o endereço está a 6,6 km."))
                .andExpect(jsonPath("$.instance").value("/api/v1/pedidos"));
    }

    @Test
    void itemEsgotadoNaoEntraNoPedido() throws Exception { // T13
        mvc.perform(json(post("/api/v1/pedidos"), """
                        {"clienteId":1,"restauranteId":1,"enderecoId":1,"itens":[{"itemId":4,"quantidade":1}],
                         "pagamento":{"forma":"PIX"}}"""))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Item indisponível"));
    }

    @Test
    void cardapioEscondeItensEsgotados() throws Exception {
        mvc.perform(get("/api/v1/restaurantes/1/cardapio"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.secoes[*].categoria").value(contains("Acompanhamentos", "Burgers")));
    }

    @Test
    void healthDoActuatorEstaNoAr() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
    }

    private String criar(String corpo) throws Exception {
        String local = mvc.perform(json(post("/api/v1/pedidos"), corpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");
        return local.substring(local.indexOf("/api/v1/pedidos/"));
    }

    private static String id(String caminhoDoPedido) {
        return caminhoDoPedido.substring(caminhoDoPedido.lastIndexOf('/') + 1);
    }

    private static RequestBuilder json(MockHttpServletRequestBuilder requisicao, String corpo) {
        return requisicao.contentType(MediaType.APPLICATION_JSON).content(corpo);
    }
}
