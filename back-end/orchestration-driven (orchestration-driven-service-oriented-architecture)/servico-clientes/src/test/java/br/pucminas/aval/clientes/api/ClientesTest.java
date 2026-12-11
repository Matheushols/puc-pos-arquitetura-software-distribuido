package br.pucminas.aval.clientes.api;

import br.pucminas.aval.testes.CpfsDeTeste;
import br.pucminas.aval.testes.ExternosSimulados;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class ClientesTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    static ExternosSimulados externos = ExternosSimulados.iniciar();

    @DynamicPropertySource
    static void externos(DynamicPropertyRegistry registro) {
        registro.add("aval.clientes.identidade-url", () -> externos.url() + "/identidade");
    }

    @AfterAll
    static void parar() {
        externos.close();
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcClient banco;
    @Autowired
    ObjectMapper json;

    @Test
    void mesmoCpfMesmoClienteEOCpfSoCifrado() throws Exception {
        UUID primeiro = cadastrar("123.456.702-40", "Lucas Andrade");
        UUID segundo = cadastrar(CpfsDeTeste.SCORE_660, "Lucas A. Andrade");
        assertThat(segundo).isEqualTo(primeiro);
        String cifrado = banco.sql("SELECT cpf_cifrado FROM cliente WHERE id = :id").param("id", primeiro)
                .query(String.class).single();
        assertThat(cifrado).doesNotContain(CpfsDeTeste.SCORE_660);
        assertThat(banco.sql("SELECT nome FROM cliente WHERE id = :id").param("id", primeiro).query(String.class)
                .single()).isEqualTo("Lucas A. Andrade");
    }

    @Test
    void cpfInvalido() throws Exception {
        interno("/interno/v1/clientes", corpo("123.456.789-00", "X")).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void documentosDoProprioClienteEVerificacao() throws Exception {
        UUID cliente = cadastrar(CpfsDeTeste.SCORE_820, "Marta Ribeiro");
        var documento = new MockMultipartFile("documento", "rg.jpg", "image/jpeg", new byte[]{1, 2, 3});
        var selfie = new MockMultipartFile("selfie", "selfie.jpg", "image/jpeg", new byte[]{4, 5, 6});

        mvc.perform(multipart("/api/v1/clientes/" + cliente + "/documentos").file(documento).file(selfie)
                .header("X-Cliente-Cpf", CpfsDeTeste.OUTRA_PESSOA)).andExpect(status().isForbidden());
        mvc.perform(multipart("/api/v1/clientes/" + cliente + "/documentos").file(documento).file(selfie)
                .header("X-Cliente-Cpf", CpfsDeTeste.SCORE_820)).andExpect(status().isCreated());

        interno("/interno/v1/clientes/" + cliente + "/verificacoes", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aprovada").value(true));
        assertThat(externos.chamadas("/identidade/v1/verificacoes").getLast().getBodyAsString()).contains("\"documentos\":2");
    }

    @Test
    void verificacaoDeClienteInexistente() throws Exception {
        interno("/interno/v1/clientes/" + UUID.randomUUID() + "/verificacoes", "").andExpect(status().isNotFound());
    }

    private UUID cadastrar(String cpf, String nome) throws Exception {
        String resposta = interno("/interno/v1/clientes", corpo(cpf, nome)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(json.readTree(resposta).get("clienteId").asText());
    }

    private static String corpo(String cpf, String nome) {
        return """
                {"cpf":"%s","nome":"%s","nascimento":"1992-03-10","email":"lucas@exemplo.com","telefone":"31999990000"}"""
                .formatted(cpf, nome);
    }

    private ResultActions interno(String caminho, String corpo) throws Exception {
        return mvc.perform(post(caminho).header("X-Chave-Servico", "chave-servico-local")
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }
}
