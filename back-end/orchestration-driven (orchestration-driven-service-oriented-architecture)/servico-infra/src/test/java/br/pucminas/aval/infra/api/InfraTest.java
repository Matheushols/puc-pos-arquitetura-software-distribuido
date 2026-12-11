package br.pucminas.aval.infra.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class InfraTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    MockMvc mvc;

    @Test
    void notificacaoEAuditoriaRepetidasGravamUmaVez() throws Exception {
        UUID pedido = UUID.randomUUID();
        for (int i = 0; i < 2; i++) {
            interno("/interno/v1/notificacoes", pedido + ":oferta", """
                    {"clienteId":"%s","pedidoId":"%s","mensagem":"Sua oferta está disponível"}"""
                    .formatted(UUID.randomUUID(), pedido)).andExpect(status().isAccepted());
            interno("/interno/v1/auditoria", pedido + ":politica", """
                    {"pedidoId":"%s","passo":"POLITICA","detalhe":"MANUAL: valor maior que 2 vezes a renda","ator":"orquestrador"}"""
                    .formatted(pedido)).andExpect(status().isAccepted());
        }
        mvc.perform(get("/api/v1/notificacoes/" + pedido))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].mensagem").value("Sua oferta está disponível"));
        mvc.perform(get("/api/v1/auditoria/" + pedido))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].passo").value("POLITICA"))
                .andExpect(jsonPath("$[0].ator").value("orquestrador"));
    }

    private ResultActions interno(String caminho, String idempotencia, String corpo) throws Exception {
        return mvc.perform(post(caminho).header("X-Chave-Servico", "chave-servico-local")
                .header("Idempotency-Key", idempotencia).contentType(MediaType.APPLICATION_JSON).content(corpo));
    }
}
