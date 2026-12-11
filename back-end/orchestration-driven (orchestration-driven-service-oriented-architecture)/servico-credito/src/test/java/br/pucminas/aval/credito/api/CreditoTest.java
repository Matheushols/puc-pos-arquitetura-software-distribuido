package br.pucminas.aval.credito.api;

import br.pucminas.aval.testes.CpfsDeTeste;
import br.pucminas.aval.testes.ExternosSimulados;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.ok;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Crédito against PostgreSQL and the simulated bureau; the internal API is the contract used by the activities. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class CreditoTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    static ExternosSimulados externos = ExternosSimulados.iniciar();

    @DynamicPropertySource
    static void externos(DynamicPropertyRegistry registro) {
        registro.add("aval.credito.biro-url", () -> externos.url() + "/biro");
        registro.add("aval.credito.avisos-url", externos::url);
    }

    @AfterAll
    static void parar() {
        externos.close();
    }

    @Autowired
    MockMvc mvc;

    @BeforeEach
    void avisosAceitos() {
        externos.limpar();
        externos.servidor().stubFor(post("/interno/v1/avisos").willReturn(ok()));
    }

    @Test
    void consultaAoBiro() throws Exception {
        interno("/interno/v1/biro/consultas", """
                {"pedidoId":"%s","cpf":"%s"}""".formatted(UUID.randomUUID(), CpfsDeTeste.SCORE_660))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.disponivel").value(true))
                .andExpect(jsonPath("$.score").value(660));
    }

    @Test
    void t19BiroForaResponde503ParaAAtividadeTentarDeNovo() throws Exception {
        interno("/interno/v1/biro/consultas", """
                {"pedidoId":"%s","cpf":"%s"}""".formatted(UUID.randomUUID(), CpfsDeTeste.BIRO_FORA))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void politicaRepetidaDevolveAMesmaDecisao() throws Exception {
        UUID pedido = UUID.randomUUID();
        String entrada = """
                {"pedidoId":"%s","valor":10000,"prazoMeses":12,"renda":4200,
                 "biro":{"disponivel":true,"score":660,"restricao":false},"risco":"NORMAL"}""".formatted(pedido);
        interno("/interno/v1/politica/avaliacoes", entrada)
                .andExpect(jsonPath("$.resultado").value("MANUAL"))
                .andExpect(jsonPath("$.taxaMensal").value(0.0349));
        String outraEntrada = entrada.replace("\"score\":660", "\"score\":450");
        interno("/interno/v1/politica/avaliacoes", outraEntrada)
                .andExpect(jsonPath("$.resultado").value("MANUAL"));
    }

    @Test
    void antifraudeComPedidosRecentesDoMesmoCpf() throws Exception {
        String cpf = CpfsDeTeste.SCORE_820;
        for (int i = 0; i < 3; i++) {
            interno("/interno/v1/biro/consultas", """
                    {"pedidoId":"%s","cpf":"%s"}""".formatted(UUID.randomUUID(), cpf)).andExpect(status().isOk());
        }
        interno("/interno/v1/fraude/avaliacoes", """
                {"pedidoId":"%s","cpf":"%s","valor":5000,"renda":4200,"chavePix":"x@ok"}"""
                .formatted(UUID.randomUUID(), cpf))
                .andExpect(jsonPath("$.nivel").value("ALTO_RISCO"));
    }

    @Test
    void analiseManualDoInicioAoAviso() throws Exception {
        UUID pedido = UUID.randomUUID();
        String abertura = """
                {"pedidoId":"%s","cpf":"%s","valor":10000,"renda":4200,"motivos":["Valor maior que 2 vezes a renda"]}"""
                .formatted(pedido, CpfsDeTeste.SCORE_660);
        String id = interno("/interno/v1/analises", abertura).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        interno("/interno/v1/analises", abertura).andExpect(status().isCreated())
                .andExpect(r -> org.assertj.core.api.Assertions.assertThat(r.getResponse().getContentAsString()).isEqualTo(id));

        mvc.perform(get("/api/v1/analises").param("status", "PENDENTE"))
                .andExpect(jsonPath("$[?(@.pedidoId == '%s')].motivo".formatted(pedido))
                        .value("Valor maior que 2 vezes a renda"));

        decidir(pedido, "true", "Ana Souza", CpfsDeTeste.SCORE_660).andExpect(status().isForbidden());
        decidir(pedido, "true", "Ana Souza", CpfsDeTeste.OUTRA_PESSOA)
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("APROVADA"));
        externos.servidor().verify(1, postRequestedFor(urlEqualTo("/interno/v1/avisos"))
                .withHeader("X-Chave-Servico", equalTo("chave-servico-local"))
                .withRequestBody(matchingJsonPath("$.tipo", equalTo("DECISAO_ANALISTA")))
                .withRequestBody(matchingJsonPath("$.aprovada", equalTo("true"))));

        decidir(pedido, "true", "Ana Souza", CpfsDeTeste.OUTRA_PESSOA).andExpect(status().isAccepted());
        externos.servidor().verify(2, postRequestedFor(urlEqualTo("/interno/v1/avisos")));
        decidir(pedido, "false", "Ana Souza", CpfsDeTeste.OUTRA_PESSOA).andExpect(status().isConflict());
    }

    @Test
    void analiseExpiradaSaiDaFila() throws Exception {
        UUID pedido = UUID.randomUUID();
        interno("/interno/v1/analises", """
                {"pedidoId":"%s","cpf":"%s","valor":10000,"renda":4200,"motivos":["x"]}"""
                .formatted(pedido, CpfsDeTeste.SCORE_660)).andExpect(status().isCreated());
        interno("/interno/v1/analises/" + pedido + "/expiracao", "").andExpect(status().isNoContent());
        decidir(pedido, "true", "Ana Souza", CpfsDeTeste.OUTRA_PESSOA).andExpect(status().isConflict());
    }

    @Test
    void rotaInternaSemChave() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/interno/v1/analises")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    private ResultActions interno(String caminho, String corpo) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(caminho)
                .header("X-Chave-Servico", "chave-servico-local")
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private ResultActions decidir(UUID pedido, String aprovada, String analista, String cpf) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .post("/api/v1/analises/" + pedido + "/decisao")
                .header("X-Analista", analista).header("X-Analista-Cpf", cpf)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"aprovada":%s,"parecer":"Holerites confirmam a renda"}""".formatted(aprovada)));
    }
}
