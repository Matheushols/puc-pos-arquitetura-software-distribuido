package br.pucminas.chave;

import br.pucminas.chave.plataforma.webhooks.VerificadorDeAssinatura;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Section 18 replayed through the HTTP API, with the clock moved from January 2027 to July 2028. The contexts only
 * talk through events, so every step that depends on another context waits for it.
 */
@AutoConfigureMockMvc
class ExemploCompletoIT extends TesteDeIntegracao {

    private static final String SENHA = "senha-de-teste";
    private static final Duration ESPERA = Duration.ofSeconds(15);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private VerificadorDeAssinatura verificador;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void dezoitoMesesDeUmContrato() throws Exception {
        String contrato = negociarAnalisarEAssinar();

        t19ContratoAssinadoChegaAosOutrosContextos(contrato);
        concluirVistoriaDeEntrada(contrato);

        pagarCompetencias(contrato, YearMonth.of(2027, 1), YearMonth.of(2027, 12));
        JsonNode cobrancas = chamar("carla", get("/api/v1/contratos/{id}/cobrancas", contrato));
        assertThat(valor(cobrancaDa(cobrancas, "2027-01"), "valor")).isEqualByComparingTo("1535.48");
        assertThat(valor(cobrancaDa(cobrancas, "2027-02"), "valor")).isEqualByComparingTo("2800.00");

        reajustarEmJaneiroDe2028(contrato);

        pagarCompetencias(contrato, YearMonth.of(2028, 1), YearMonth.of(2028, 2));
        pagarMarcoComOitoDiasDeAtraso(contrato);
        pagarCompetencias(contrato, YearMonth.of(2028, 4), YearMonth.of(2028, 6));

        rescindirComDevolucaoEmQuinzeDeJulho(contrato);
        vistoriaDeSaidaEAcerto(contrato);
        conferirRepasses();
    }

    private String negociarAnalisarEAssinar() throws Exception {
        irPara("2027-01-04T09:00");
        String anuncio = chamar("antonio", post("/api/v1/anuncios"), """
                {"logradouro": "Rua Pernambuco, 1000, apto 302", "bairro": "Funcionários",
                 "cidade": "Belo Horizonte", "quartos": 2, "areaM2": 68, "valorPedido": 2950.00}""")
                .get("id").asText();
        String proposta = chamar("carla", post("/api/v1/anuncios/{id}/propostas", anuncio), """
                {"valor": 2700.00, "entradaDesejada": "2027-01-15"}""").get("id").asText();

        irPara("2027-01-05T10:00");
        chamar("antonio", post("/api/v1/propostas/{id}/contrapropostas", proposta), "{\"valor\": 2800.00}");
        JsonNode aceita = chamar("carla", post("/api/v1/propostas/{id}/aceite", proposta), "");
        assertThat(aceita.get("status").asText()).isEqualTo("ACEITA");

        chamar("marina", post("/api/v1/propostas/{id}/analise", proposta), """
                {"rendas": [{"titular": "INQUILINO", "cpf": "529.982.247-25", "valor": 9500.00}]}""");

        executar("carla", post("/api/v1/propostas/{id}/contrato", proposta), """
                {"garantia": {"modalidade": "CAUCAO", "valor": 8400.01}}""", status().isUnprocessableEntity());
        String contrato = chamar("carla", post("/api/v1/propostas/{id}/contrato", proposta), """
                {"garantia": {"modalidade": "CAUCAO", "valor": 5600.00}}""").get("id").asText();

        irPara("2027-01-12T14:00");
        assinar(contrato, "locador");
        assinar(contrato, "locatario");
        assertThat(chamar("carla", get("/api/v1/contratos/{id}", contrato)).get("status").asText())
                .isEqualTo("VIGENTE");
        return contrato;
    }

    /** T19: Anúncios, Financeiro and Vistorias react to ContratoAssinado, each in its own transaction. */
    private void t19ContratoAssinadoChegaAosOutrosContextos(String contrato) throws Exception {
        String anuncio = chamar("carla", get("/api/v1/contratos/{id}", contrato)).get("anuncioId").asText();
        await().atMost(ESPERA).untilAsserted(() -> {
            assertThat(chamar("carla", get("/api/v1/anuncios/{id}", anuncio)).get("status").asText())
                    .isEqualTo("ALUGADO");
            assertThat(valor(chamar("carla", get("/api/v1/contratos/{id}/caucao", contrato)), "depositado"))
                    .isEqualByComparingTo("5600.00");
            JsonNode vistorias = chamar("paulo", get("/api/v1/contratos/{id}/vistorias", contrato));
            assertThat(vistorias).hasSize(1);
            assertThat(vistorias.get(0).get("agendadaPara").asText()).isEqualTo("2027-01-14");
        });
    }

    private void concluirVistoriaDeEntrada(String contrato) throws Exception {
        irPara("2027-01-14T10:00");
        String entrada = chamar("paulo", get("/api/v1/contratos/{id}/vistorias", contrato)).get(0).get("id").asText();
        chamar("paulo", post("/api/v1/vistorias/{id}/conclusao", entrada), """
                {"ambientes": [
                  {"nome": "Quarto", "itens": [{"nome": "parede", "estado": "BOM"}, {"nome": "piso", "estado": "BOM"}]},
                  {"nome": "Sala", "itens": [{"nome": "piso", "estado": "BOM"}]}
                ]}""");
    }

    /** Section 18.6: the job on 15/01/2028, the index from WireMock (4,50%), and a second try refused. */
    private void reajustarEmJaneiroDe2028(String contrato) throws Exception {
        irPara("2028-01-15T06:00");
        chamar("operacao", post("/admin/locacao/reajustes"), "");
        assertThat(valor(chamar("carla", get("/api/v1/contratos/{id}", contrato)), "aluguelVigente"))
                .isEqualByComparingTo("2926.00");

        JsonNode erro = executar("operacao", post("/admin/locacao/contratos/{id}/reajuste", contrato), "",
                status().isConflict());
        assertThat(erro.get("type").asText()).endsWith("reajuste-antes-de-um-ano");
        // Financeiro must know the new rent before the charge of February 2028 is created.
        aguardarAluguelNaProjecao(contrato);
    }

    /** Section 18.7: due on 10/04/2028, paid on 18/04/2028. */
    private void pagarMarcoComOitoDiasDeAtraso(String contrato) throws Exception {
        String cobranca = gerarCobranca(contrato, YearMonth.of(2028, 3));
        irPara("2028-04-18T11:00");
        JsonNode devido = chamar("carla", get("/api/v1/cobrancas/{id}/valor-devido", cobranca));
        assertThat(valor(devido, "multa")).isEqualByComparingTo("292.60");
        assertThat(valor(devido, "juros")).isEqualByComparingTo("7.80");
        assertThat(valor(devido, "total")).isEqualByComparingTo("3226.40");
        pagar(cobranca, LocalDate.of(2028, 4, 18), new BigDecimal("3226.40"));
    }

    /** Section 18.8. */
    private void rescindirComDevolucaoEmQuinzeDeJulho(String contrato) throws Exception {
        irPara("2028-06-10T15:00");
        JsonNode simulacao = chamar("carla", get("/api/v1/contratos/{id}/simulacao-rescisao", contrato)
                .param("devolucao", "2028-07-15").param("motivo", "OUTRO"));
        assertThat(simulacao.get("mesesRestantes").asInt()).isEqualTo(12);
        assertThat(valor(simulacao, "multa")).isEqualByComparingTo("3511.20");

        chamar("carla", post("/api/v1/contratos/{id}/rescisao", contrato),
                "{\"devolucao\": \"2028-07-15\", \"motivo\": \"OUTRO\"}");
        await().atMost(ESPERA).untilAsserted(() ->
                assertThat(chamar("paulo", get("/api/v1/contratos/{id}/vistorias", contrato))).hasSize(2));
    }

    /** Section 18.9: the repair of 450,00 and the settlement of the deposit, 317,38 back to Carla. */
    private void vistoriaDeSaidaEAcerto(String contrato) throws Exception {
        irPara("2028-07-15T10:00");
        JsonNode vistorias = chamar("paulo", get("/api/v1/contratos/{id}/vistorias", contrato));
        String saida = StreamSupport.stream(vistorias.spliterator(), false)
                .filter(v -> v.get("tipo").asText().equals("SAIDA")).findFirst().orElseThrow().get("id").asText();

        executar("paulo", post("/api/v1/vistorias/{id}/reparos", saida), """
                {"ambiente": "Quarto", "item": "piso", "estado": "DESGASTE_NATURAL",
                 "descricao": "piso riscado", "orcamento": 300.00}""", status().isUnprocessableEntity());
        chamar("paulo", post("/api/v1/vistorias/{id}/reparos", saida), """
                {"ambiente": "Quarto", "item": "parede", "estado": "DANIFICADO",
                 "descricao": "pintura da parede do quarto com manchas", "orcamento": 450.00}""");
        chamar("paulo", post("/api/v1/vistorias/{id}/conclusao", saida), """
                {"ambientes": [
                  {"nome": "Quarto", "itens": [{"nome": "parede", "estado": "DANIFICADO", "observacao": "manchas"},
                                               {"nome": "piso", "estado": "DESGASTE_NATURAL"}]},
                  {"nome": "Sala", "itens": [{"nome": "piso", "estado": "BOM"}]}
                ]}""");

        await().atMost(ESPERA).untilAsserted(() -> {
            JsonNode acerto = chamar("carla", get("/api/v1/contratos/{id}/caucao", contrato)).get("acerto");
            assertThat(acerto).isNotNull();
            assertThat(valor(acerto, "totalDebitos")).isEqualByComparingTo("5282.62");
            assertThat(valor(acerto, "devolvido")).isEqualByComparingTo("317.38");
            assertThat(valor(acerto, "cobrado")).isEqualByComparingTo("0");
        });
        JsonNode julho = cobrancaDa(chamar("carla", get("/api/v1/contratos/{id}/cobrancas", contrato)), "2028-07");
        assertThat(valor(julho, "valor")).isEqualByComparingTo("1321.42");
        assertThat(julho.get("status").asText()).isEqualTo("COMPENSADA");

        String anuncio = chamar("carla", get("/api/v1/contratos/{id}", contrato)).get("anuncioId").asText();
        await().atMost(ESPERA).untilAsserted(() -> {
            assertThat(chamar("carla", get("/api/v1/contratos/{id}", contrato)).get("status").asText())
                    .isEqualTo("ENCERRADO");
            assertThat(chamar("antonio", get("/api/v1/anuncios/{id}", anuncio)).get("status").asText())
                    .isEqualTo("DESOCUPADO");
            assertThat(notificador.assuntosPara(Pessoas.CARLA)).contains("Acerto da caução");
        });
    }

    /** Section 18.5 and 18.7: full month 2.576,00; the late one 2.968,29. */
    private void conferirRepasses() throws Exception {
        irPara("2028-07-20T08:00");
        await().atMost(ESPERA).untilAsserted(() ->
                assertThat(chamar("antonio", get("/api/v1/proprietarios/{id}/repasses", Pessoas.ANTONIO.valor())))
                        .hasSize(18));
        chamar("operacao", post("/admin/financeiro/repasses"), "");
        JsonNode repasses = chamar("antonio", get("/api/v1/proprietarios/{id}/repasses", Pessoas.ANTONIO.valor()));
        assertThat(StreamSupport.stream(repasses.spliterator(), false).map(r -> valor(r, "liquido")))
                .anySatisfy(v -> assertThat(v).isEqualByComparingTo("2576.00"))
                .anySatisfy(v -> assertThat(v).isEqualByComparingTo("2968.29"));
        assertThat(repasses).allSatisfy(r -> assertThat(r.get("status").asText()).isEqualTo("REALIZADO"));

        executar("carla", get("/api/v1/proprietarios/{id}/repasses", Pessoas.ANTONIO.valor()), null,
                status().isForbidden());
    }

    private void pagarCompetencias(String contrato, YearMonth primeira, YearMonth ultima) throws Exception {
        for (YearMonth mes = primeira; !mes.isAfter(ultima); mes = mes.plusMonths(1)) {
            String cobranca = gerarCobranca(contrato, mes);
            LocalDate vencimento = mes.plusMonths(1).atDay(10);
            irPara(vencimento + "T12:00");
            JsonNode devido = chamar("carla", get("/api/v1/cobrancas/{id}/valor-devido", cobranca));
            pagar(cobranca, vencimento, valor(devido, "total"));
        }
    }

    /** RF07: the job creates the charge 10 days before it is due. */
    private String gerarCobranca(String contrato, YearMonth competencia) throws Exception {
        irPara(competencia.plusMonths(1).atDay(10).minusDays(10) + "T01:00");
        chamar("operacao", post("/admin/financeiro/cobrancas"), "");
        return cobrancaDa(chamar("carla", get("/api/v1/contratos/{id}/cobrancas", contrato)), competencia.toString())
                .get("id").asText();
    }

    /** The projection is internal to Financeiro and the API only shows it through the charges it creates. */
    private void aguardarAluguelNaProjecao(String contrato) {
        await().atMost(ESPERA).untilAsserted(() -> assertThat(jdbc.sql("""
                        SELECT count(*) FROM financeiro.aluguel_vigente WHERE contrato_id = ?::uuid""")
                .param(contrato).query(Integer.class).single()).isEqualTo(2));
    }

    // ---- HTTP helpers ----------------------------------------------------------------------------------------

    private void assinar(String contrato, String papel) throws Exception {
        String corpo = """
                {"event": "signer.completed", "envelope_id": "env-1", "reference": "%s", "signer": {"role": "%s"}}"""
                .formatted(contrato, papel);
        webhook("/webhooks/assinatura", corpo);
    }

    private void pagar(String cobranca, LocalDate data, BigDecimal valor) throws Exception {
        long centavos = valor.movePointRight(2).longValueExact();
        String corpo = """
                {"event": "charge.paid", "charge_id": "%s", "paid_at": "%s", "amount_cents": %d}"""
                .formatted(cobranca, data, centavos);
        webhook("/webhooks/pagamento", corpo);
    }

    private void webhook(String caminho, String corpo) throws Exception {
        mvc.perform(post(caminho).contentType(MediaType.APPLICATION_JSON).content(corpo)
                        .header(VerificadorDeAssinatura.CABECALHO, verificador.assinar(corpo)))
                .andExpect(status().isAccepted());
    }

    private JsonNode chamar(String login, MockHttpServletRequestBuilder pedido) throws Exception {
        return executar(login, pedido, null, status().is2xxSuccessful());
    }

    private JsonNode chamar(String login, MockHttpServletRequestBuilder pedido, String corpo) throws Exception {
        return executar(login, pedido, corpo, status().is2xxSuccessful());
    }

    private JsonNode executar(String login, MockHttpServletRequestBuilder pedido, String corpo,
                              ResultMatcher esperado) throws Exception {
        pedido.with(httpBasic(login, SENHA));
        if (corpo != null && !corpo.isEmpty()) pedido.contentType(MediaType.APPLICATION_JSON).content(corpo);
        String resposta = mvc.perform(pedido).andExpect(esperado).andReturn().getResponse().getContentAsString();
        return resposta.isEmpty() ? json.nullNode() : json.readTree(resposta);
    }

    private static JsonNode cobrancaDa(JsonNode cobrancas, String competencia) {
        return StreamSupport.stream(cobrancas.spliterator(), false)
                .filter(c -> c.get("tipo").asText().equals("ALUGUEL"))
                .filter(c -> c.get("competencia").asText().equals(competencia))
                .findFirst().orElseThrow(() -> new AssertionError("sem cobrança de " + competencia));
    }

    private static BigDecimal valor(JsonNode no, String campo) {
        return no.get(campo).decimalValue();
    }
}
