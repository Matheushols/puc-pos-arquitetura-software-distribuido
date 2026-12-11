package br.pucminas.aval.solicitacoes.api;

import br.pucminas.aval.fluxo.CodecCifrado;
import br.pucminas.aval.fluxo.Concessao;
import br.pucminas.aval.fluxo.ConcessaoWorkflow;
import br.pucminas.aval.testes.CpfsDeTeste;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowClientOptions;
import io.temporal.testing.TestEnvironmentOptions;
import io.temporal.testing.TestWorkflowEnvironment;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The business service against PostgreSQL and Temporal's test server, with a stand-in flow. */
@SpringBootTest(properties = "spring.main.allow-bean-definition-overriding=true")
@AutoConfigureMockMvc
@Testcontainers
class SolicitacoesTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    static TestWorkflowEnvironment temporal = iniciarTemporal();

    static TestWorkflowEnvironment iniciarTemporal() {
        var ambiente = TestWorkflowEnvironment.newInstance(TestEnvironmentOptions.newBuilder()
                .setWorkflowClientOptions(WorkflowClientOptions.newBuilder()
                        .setDataConverter(CodecCifrado.conversor("segredo-temporal-local")).build())
                .build());
        ambiente.newWorker(Concessao.FILA).registerWorkflowImplementationTypes(FluxoFalso.class);
        ambiente.start();
        return ambiente;
    }

    @AfterAll
    static void parar() {
        temporal.close();
    }

    @TestConfiguration
    static class TemporalDeTeste {
        @Bean
        WorkflowClient clienteTemporal() {
            return temporal.getWorkflowClient();
        }
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    JdbcClient banco;

    @Test
    void pedidoAceitoEAcompanhadoPeloDono() throws Exception {
        String cpf = CpfsDeTeste.SCORE_660;
        UUID pedido = solicitar(cpf, "8000", "4200");
        aguardar(pedido, cpf, "OFERTA_DISPONIVEL");
        mvc.perform(get("/api/v1/solicitacoes/" + pedido).header("X-Cliente-Cpf", cpf))
                .andExpect(jsonPath("$.oferta.valorParcela").value(1034.23))
                .andExpect(jsonPath("$.etapas[0].situacao").value("EM_ANALISE"));

        acao(pedido, "aceite", cpf, "{\"aceita\":true}").andExpect(status().isAccepted());
        aguardar(pedido, cpf, "AGUARDANDO_ASSINATURA");
        cancelar(pedido, cpf);
        aguardar(pedido, cpf, "CANCELADO");
        assertThat(banco.sql("SELECT finalizado FROM pedido WHERE id = :id").param("id", pedido)
                .query(Boolean.class).single()).isTrue();
    }

    @Test
    void t17SegundoPedidoDoMesmoCpfEmAndamento() throws Exception {
        String cpf = CpfsDeTeste.SCORE_820;
        UUID primeiro = solicitar(cpf, "8000", "4200");
        pedido(cpf, "5000", "4200").andExpect(status().isConflict());

        cancelar(primeiro, cpf);
        aguardar(primeiro, cpf, "CANCELADO");
        UUID segundo = solicitar(cpf, "5000", "4200");
        assertThat(segundo).isNotEqualTo(primeiro);
        cancelar(segundo, cpf);
    }

    @Test
    void t18AceiteDeOutroCliente() throws Exception {
        String cpf = CpfsDeTeste.SCORE_560;
        UUID pedido = solicitar(cpf, "8000", "4200");
        aguardar(pedido, cpf, "OFERTA_DISPONIVEL");
        acao(pedido, "aceite", CpfsDeTeste.OUTRA_PESSOA, "{\"aceita\":true}").andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/solicitacoes/" + pedido).header("X-Cliente-Cpf", CpfsDeTeste.OUTRA_PESSOA))
                .andExpect(status().isForbidden());
        cancelar(pedido, cpf);
    }

    @Test
    void aceiteDepoisDasSetentaEDuasHoras() throws Exception {
        String cpf = CpfsDeTeste.SCORE_700;
        UUID pedido = solicitar(cpf, "8000", "4200");
        aguardar(pedido, cpf, "OFERTA_DISPONIVEL");
        temporal.sleep(Duration.ofHours(73));
        acao(pedido, "aceite", cpf, "{\"aceita\":true}")
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.title").value("Oferta expirada"));
    }

    @Test
    void decisaoDoAnalistaChegaComoAvisoESinal() throws Exception {
        String cpf = CpfsDeTeste.COM_RESTRICAO;
        UUID pedido = solicitar(cpf, "10000", "4200");
        aguardar(pedido, cpf, "ANALISE_MANUAL");
        mvc.perform(post("/interno/v1/avisos").header("X-Chave-Servico", "chave-servico-local")
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"pedidoId":"%s","tipo":"DECISAO_ANALISTA","aprovada":true,"parecer":"ok"}""".formatted(pedido)))
                .andExpect(status().isAccepted());
        aguardar(pedido, cpf, "OFERTA_DISPONIVEL");
        acao(pedido, "chave-pix", cpf, "{\"chave\":\"nova@ok\"}").andExpect(status().isConflict());
        cancelar(pedido, cpf);
    }

    @Test
    void foraDosLimites() throws Exception {
        String cpf = CpfsDeTeste.BIRO_FORA;
        pedido(cpf, "60000", "4200").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("deve ser menor que ou igual")));
        pedido(cpf, "5000", "1000").andExpect(status().isUnprocessableEntity());
        mvc.perform(post("/api/v1/solicitacoes").header("X-Cliente-Cpf", cpf).contentType(MediaType.APPLICATION_JSON)
                        .content(corpo(cpf, "5000", "4200").replace("1992-03-10", "1940-01-01")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("A idade precisa estar entre 18 e 75 anos."));
        mvc.perform(post("/api/v1/solicitacoes").header("X-Cliente-Cpf", "12345678900").contentType(MediaType.APPLICATION_JSON)
                        .content(corpo("12345678900", "5000", "4200")))
                .andExpect(status().isUnprocessableEntity());
        pedido(CpfsDeTeste.SCORE_450, "5000", "4200", CpfsDeTeste.OUTRA_PESSOA).andExpect(status().isForbidden());
    }

    private UUID solicitar(String cpf, String valor, String renda) throws Exception {
        String resposta = pedido(cpf, valor, renda).andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(json.readTree(resposta).get("pedidoId").asText());
    }

    private ResultActions pedido(String cpf, String valor, String renda) throws Exception {
        return pedido(cpf, valor, renda, cpf);
    }

    private ResultActions pedido(String cpf, String valor, String renda, String chamador) throws Exception {
        return mvc.perform(post("/api/v1/solicitacoes").header("X-Cliente-Cpf", chamador)
                .contentType(MediaType.APPLICATION_JSON).content(corpo(cpf, valor, renda)));
    }

    private static String corpo(String cpf, String valor, String renda) {
        return """
                {"cpf":"%s","nome":"Lucas Andrade","nascimento":"1992-03-10","email":"lucas@exemplo.com",
                 "telefone":"31999990000","valor":%s,"prazoMeses":12,"renda":%s,"chavePix":"lucas@ok"}"""
                .formatted(cpf, valor, renda);
    }

    private ResultActions acao(UUID pedido, String acao, String cpf, String corpo) throws Exception {
        return mvc.perform(post("/api/v1/solicitacoes/" + pedido + "/" + acao).header("X-Cliente-Cpf", cpf)
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private void cancelar(UUID pedido, String cpf) throws Exception {
        acao(pedido, "cancelamento", cpf, "{\"motivo\":\"teste\"}").andExpect(status().isAccepted());
    }

    private void aguardar(UUID pedido, String cpf, String situacao) throws Exception {
        long limite = System.currentTimeMillis() + 10_000;
        String atual = null;
        while (System.currentTimeMillis() < limite) {
            String corpo = mvc.perform(get("/api/v1/solicitacoes/" + pedido).header("X-Cliente-Cpf", cpf))
                    .andReturn().getResponse().getContentAsString();
            atual = json.readTree(corpo).path("situacao").asText();
            if (situacao.equals(atual)) {
                return;
            }
            Thread.sleep(50);
        }
        assertThat(atual).isEqualTo(situacao);
    }
}
