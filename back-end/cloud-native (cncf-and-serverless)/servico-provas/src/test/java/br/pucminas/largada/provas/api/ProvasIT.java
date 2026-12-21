package br.pucminas.largada.provas.api;

import br.pucminas.largada.plataforma.teste.Infraestrutura;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.nats.client.Connection;
import io.nats.client.JetStreamApiException;
import io.nats.client.Nats;
import io.nats.client.api.MessageInfo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ProvasIT {

    static final String PROVA = """
            {"nome":"Corrida da Liberdade","largada":"2027-04-25T06:00:00-03:00","cidade":"Belo Horizonte",
             "vagas":12000,"aberturaInscricoes":"2027-03-02T10:00:00-03:00",
             "lotes":[{"nome":"1o lote","preco":120.00,"ateQuantidade":6000},{"nome":"2o lote","preco":150.00}],
             "pontos":[{"codigo":"LARGADA","ordem":0,"distanciaM":0},{"codigo":"KM5","ordem":1,"distanciaM":5000},
                       {"codigo":"CHEGADA","ordem":2,"distanciaM":10000}],
             "categorias":[{"nome":"M","peitoDe":1,"peitoAte":12000},{"nome":"F","peitoDe":20001,"peitoAte":32000}]}""";

    @DynamicPropertySource
    static void ambiente(DynamicPropertyRegistry registro) {
        Infraestrutura.registrar(registro);
    }

    @LocalServerPort
    int porta;

    @Autowired
    ObjectMapper json;

    RestClient api() {
        return RestClient.builder().baseUrl("http://localhost:" + porta)
                .defaultStatusHandler(HttpStatusCode::isError, (pedido, resposta) -> { }).build();
    }

    @Test
    void sem_a_chave_do_organizador_nao_cria_prova() {
        var resposta = api().post().uri("/api/provas").contentType(MediaType.APPLICATION_JSON).body(PROVA)
                .retrieve().toEntity(String.class);

        assertThat(resposta.getStatusCode().value()).isEqualTo(401);
    }

    @Test
    void publicar_avisa_os_outros_servicos_pelo_jetstream() throws Exception {
        JsonNode criada = api().post().uri("/api/provas").header("X-Chave", "chave-organizador")
                .contentType(MediaType.APPLICATION_JSON).body(PROVA).retrieve().body(JsonNode.class);
        String id = criada.path("id").asText();

        JsonNode publicada = api().post().uri("/api/provas/{id}/publicacao", id).header("X-Chave", "chave-organizador")
                .retrieve().body(JsonNode.class);

        assertThat(publicada.path("status").asText()).isEqualTo("PUBLICADA");
        JsonNode evento = json.readTree(ultimaMensagem("eventos.prova.publicada").getData());
        assertThat(evento.path("id").asText()).isEqualTo(id);
        assertThat(evento.path("pontos")).hasSize(3);
    }

    @Test
    void prova_invalida_responde_422_com_problema() {
        var resposta = api().post().uri("/api/provas").header("X-Chave", "chave-organizador")
                .contentType(MediaType.APPLICATION_JSON).body(PROVA.replace("\"vagas\":12000", "\"vagas\":20000"))
                .retrieve().toEntity(JsonNode.class);

        assertThat(resposta.getStatusCode().value()).isEqualTo(422);
        assertThat(resposta.getBody().path("type").asText()).endsWith("/problemas/prova-invalida");
    }

    private MessageInfo ultimaMensagem(String assunto) throws IOException, InterruptedException, JetStreamApiException {
        try (Connection conexao = Nats.connect(Infraestrutura.natsUrl())) {
            return conexao.jetStreamManagement().getLastMessage("EVENTOS", assunto);
        }
    }
}
