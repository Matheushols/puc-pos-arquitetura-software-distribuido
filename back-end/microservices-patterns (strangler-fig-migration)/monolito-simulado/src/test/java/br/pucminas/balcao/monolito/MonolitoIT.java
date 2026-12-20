package br.pucminas.balcao.monolito;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class MonolitoIT {

    private static final String ARTERIS = "7891000100103";
    private static final String DIPIRONA = "7891000100301";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> BANCO = new PostgreSQLContainer<>("postgres:16-alpine")
            .withCommand("postgres", "-c", "wal_level=logical")
            .withEnv("DEBEZIUM_DB_PASSWORD", "debezium-teste")
            .withCopyFileToContainer(MountableFile.forHostPath(
                    Path.of(System.getProperty("balcao.raiz"), "docker", "db", "legado")), "/docker-entrypoint-initdb.d");

    @Autowired
    MockMvc http;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    ObjectMapper json;

    @Test
    void loginEmiteTokenSemCpfEmClaro() throws Exception {
        String corpo = new String(Base64.getUrlDecoder().decode(entrar("juliana").split("\\.")[1]));
        assertThat(corpo).contains("cpf_hash", "cpf_ref").doesNotContain("52998224725");
        http.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"usuario\":\"juliana\",\"senha\":\"errada\"}")).andExpect(status().isUnauthorized());
    }

    @Test
    void aBuscaAntigaNaoAchaComErroDeDigitacao() throws Exception {
        http.perform(get("/api/busca").param("q", "Arteris")).andExpect(jsonPath("$.total").value(1));
        http.perform(get("/api/busca").param("q", "arteiris 50")).andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void aDisponibilidadeAntigaOfereceAteAUltimaUnidade() throws Exception {
        http.perform(get("/api/disponibilidade/7891000100608").param("lat", "-3.7372").param("lon", "-38.5020"))
                .andExpect(jsonPath("$.lojas[*].distanciaKm", contains(1.2, 2.1, 2.8, 3.9)));
    }

    @Test
    void pedidoAntigoReservaNaColunaWebERetiradaDaBaixa() throws Exception {
        String token = entrar("renata");
        String resposta = http.perform(post("/api/app/pedidos").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lojaId\":15,\"itens\":[{\"sku\":\"%s\",\"quantidade\":2}]}".formatted(ARTERIS)))
                .andExpect(status().isAccepted()).andExpect(header().string("X-Caminho", "legado"))
                .andReturn().getResponse().getContentAsString();
        String id = json.readTree(resposta).get("id").asText();
        assertThat(coluna("qt_reservada_web", 15, ARTERIS)).isEqualByComparingTo("2");

        http.perform(get("/api/app/pedidos/" + id).header("Authorization", "Bearer " + token)).andExpect(status().isOk());
        http.perform(get("/api/app/pedidos/" + id).header("Authorization", "Bearer " + entrar("juliana")))
                .andExpect(status().isNotFound());

        http.perform(post("/pdv-teste/retirada-web/" + id.substring(2))).andExpect(status().isOk());
        assertThat(coluna("qt_reservada_web", 15, ARTERIS)).isEqualByComparingTo("0");
        assertThat(coluna("qt_atual", 15, ARTERIS)).isEqualByComparingTo("11");
    }

    @Test
    void produtoFracionadoBaixaEmCaixas() throws Exception {
        http.perform(post("/pdv-teste/venda").contentType(MediaType.APPLICATION_JSON)
                .content("{\"loja\":12,\"sku\":\"%s\",\"qtd\":3}".formatted(DIPIRONA))).andExpect(status().isOk());
        assertThat(coluna("qt_atual", 12, DIPIRONA)).isEqualByComparingTo("7.7");
    }

    @Test
    void retiradaDoAppRepetidaBaixaUmaVez() throws Exception {
        String corpo = "{\"pedidoId\":\"%s\",\"loja\":14,\"itens\":[{\"sku\":\"%s\",\"quantidade\":1}]}"
                .formatted(UUID.randomUUID(), ARTERIS);
        for (int i = 0; i < 2; i++) {
            http.perform(post("/integracao/retiradas").contentType(MediaType.APPLICATION_JSON).content(corpo))
                    .andExpect(status().isOk());
        }
        assertThat(coluna("qt_atual", 14, ARTERIS)).isEqualByComparingTo("3");
    }

    private String entrar(String usuario) throws Exception {
        return json.readTree(http.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"usuario\":\"%1$s\",\"senha\":\"%1$s\"}".formatted(usuario)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("token").asText();
    }

    private BigDecimal coluna(String coluna, int loja, String ean) {
        return jdbc.queryForObject("SELECT " + coluna + " FROM estoque_loja WHERE cd_loja = ? AND cd_ean = ?",
                BigDecimal.class, loja, ean);
    }
}
